package com.example.calendar4;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.CalParamRecord;
import com.example.calendar4.records.SyncQueueRecord;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Task 143/203: синхронизация CalParamRecord с сервером + выгрузка/приём SYNC_QUEUE.
 * Инициализируется параметрами из ParamsActivity (editTextAddress/editTextName/editTextPassword).
 * Отправляет POST JSON (ContentType=CalParamRecord, дата/время обновления, все поля параметров)
 * с Basic-авторизацией; в ответе ожидает подтверждение и номер сессии.
 * По успешному обмену корректирует запись CALPARAM только в поле SyncTime.
 * Вместе с CalParamRecord передаёт все записи таблицы SYNC_QUEUE (сортировка по created_at ASC,
 * пакетами по 20 записей). После успешной передачи пакета стирает отправленные записи из локальной таблицы.
 * После выгрузки всей очереди — приёма входящей QUEUE с сервера в память
 * (Map<String, List<SyncQueueRecord>>, сгруппировано по table_name) для разбора по таблицам в цикле.
 * Контакты (CONTACTS) не передаются — персональные данные, требуют шифрования по закону РФ.
 */
public class SynchroCal {

    public interface SynchroListener {
        void onSyncSuccess(String session, String message, int acceptedCount);
        void onSyncError(String error);
        /**
         * Task 203: вызван после приёма входящей QUEUE с сервера в память.
         * incomingQueue — Map, ключ = table_name, значение = список SyncQueueRecord для этой таблицы.
         */
        void onIncomingQueueReceived(Map<String, List<SyncQueueRecord>> incomingQueue);
    }

    public static final String CONTENT_TYPE_CALPARAM = "CalParamRecord";
    public static final String CONTENT_TYPE_SYNC_QUEUE = "SyncQueue";
    private static final String TAG = "SynchroCal";
    private static final String[] STATUS_KEYS = {"Status", "Result", "Confirmation"};
    private static final String[] SESSION_KEYS = {"Session", "SessionId", "SessionID", "session"};
    private static final String ACCEPTED_QUEUE_KEY = "acceptedqueueu";
    // Размер пакета записей SYNC_QUEUE за один POST (Task 203: 10-20, взято 20)
    private static final int QUEUE_BATCH_SIZE = 20;
    // Номер сессии последнего успешного обмена (участвует в дальнейшей синхронизации)
    private static String currentSession = null;

    private final Context appContext;
    private final String address;
    private final String name;
    private final String password;
    private final ExecutorService executor;
    private final Handler mainHandler;

    public SynchroCal(Context context, String address, String name, String password) {
        appContext = context.getApplicationContext();
        this.address = address;
        this.name = name;
        this.password = password;
        executor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    /** Номер сессии последнего успешного обмена (null — обмена ещё не было). */
    public static String getSession() {
        return currentSession;
    }

    public void shutdown() {
        if (executor != null && !executor.isShutdown()) executor.shutdown();
    }

    /**
     * Task 203: основной цикл синхронизации.
     * 1. Отправляет CalParamRecord + пакеты SYNC_QUEUE на сервер.
     * 2. После каждого успешного пакета стирает отправленные записи из SYNC_QUEUE.
     * 3. После выгрузки всей очереди — приём входящей QUEUE с сервера в память (Map).
     */
    public void synchronize(final CalParamRecord record, final SynchroListener listener) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // 1. Загружаем все локальные записи SYNC_QUEUE (ранние → поздние)
                    List<SyncQueueRecord> queueRecords = ManageSQLDatabase.getInstance(appContext)
                            .getSyncQueueRecords();

                    // 2. Отправляем CalParamRecord + SYNC_QUEUE пакетами
                    int totalSent = 0;
                    int queueIndex = 0;
                    boolean firstBatch = true;
                    while (queueIndex < queueRecords.size() || firstBatch) {
                        firstBatch = false;
                        if (queueIndex >= queueRecords.size()) break;

                        // Формируем пакет из QUEUE_BATCH_SIZE записей
                        int endIndex = Math.min(queueIndex + QUEUE_BATCH_SIZE, queueRecords.size());
                        List<SyncQueueRecord> batch = queueRecords.subList(queueIndex, endIndex);

                        String response = postJson(buildRequest(record, batch));
                        handleResponse(record, response, listener);

                        // Парсим acceptedqueueu из ответа
                        int accepted = parseAcceptedQueue(response);
                        totalSent += accepted;

                        // Удаляем отправленные записи из локальной таблицы
                        List<Integer> idsToDelete = new ArrayList<>();
                        for (SyncQueueRecord rec : batch) {
                            if (rec.id != null) idsToDelete.add(rec.id);
                        }
                        ManageSQLDatabase.getInstance(appContext).deleteSyncQueueRecords(idsToDelete);

                        queueIndex = endIndex;
                    }

                    if (totalSent > 0) {
                        Log.i(TAG, "Sent " + totalSent + " SYNC_QUEUE records to server");
                    }

                    // 3. Приём входящей QUEUE с сервера в память (не в таблицу), сгруппировано по table_name
                    Map<String, List<SyncQueueRecord>> incomingQueue = receiveIncomingQueue(listener);
                    if (incomingQueue != null && !incomingQueue.isEmpty()) {
                        notifyIncomingQueue(listener, incomingQueue);
                    }

                    notifySuccess(listener, currentSession != null ? currentSession : "",
                            "Синхронизация " + CONTENT_TYPE_CALPARAM + " и SYNC_QUEUE выполнена", totalSent);
                } catch (Exception e) {
                    Log.e(TAG, "synchronize", e);
                    notifyError(listener, "Ошибка синхронизации: " + e.getMessage());
                }
            }
        });
    }

    // Запрос: тип содержимого + дата последней синхронизации + все поля параметров + пакет SYNC_QUEUE
    private String buildRequest(CalParamRecord record, List<SyncQueueRecord> queueBatch) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ContentType", CONTENT_TYPE_CALPARAM);
        body.put("LastSyncDate", orNull(record.SyncTime));
        body.put("Updated", nowStamp());
        JSONObject rec = new JSONObject();
        rec.put("id", orNull(record.id));
        rec.put("Address", orNull(record.Address));
        rec.put("Name", orNull(record.Name));
        rec.put("Password", orNull(record.Password));
        rec.put("Vedushii", orNull(record.Vedushii));
        rec.put("VedushiiID", orNull(record.VedushiiID));
        rec.put("StartPage", orNull(record.StartPage));
        rec.put("Button1Id", orNull(record.Button1Id));
        rec.put("Button2Id", orNull(record.Button2Id));
        rec.put("Button3Id", orNull(record.Button3Id));
        rec.put("Button4Id", orNull(record.Button4Id));
        rec.put("Button5Id", orNull(record.Button5Id));
        rec.put("Height", orNull(record.Height));
        rec.put("Weight", orNull(record.Weight));
        rec.put("Age", orNull(record.Age));
        rec.put("AttachFolder", orNull(record.AttachFolder));
        rec.put("DBName", orNull(record.DBName));
        body.put("Record", rec);

        // Добавляем пакет записей SYNC_QUEUE (если есть)
        JSONArray queueArray = new JSONArray();
        if (queueBatch != null) {
            for (SyncQueueRecord qr : queueBatch) {
                JSONObject qItem = new JSONObject();
                qItem.put("id", orNull(qr.id));
                qItem.put("created_at", orNull(qr.created_at));
                qItem.put("table_name", orNull(qr.table_name));
                qItem.put("record_id", orNull(qr.record_id));
                qItem.put("operation", orNull(qr.operation));
                // delta_json уже строка JSON — парсим её в объект для вложения
                if (qr.delta_json != null && !qr.delta_json.trim().isEmpty()) {
                    try {
                        qItem.put("delta_json", new JSONObject(qr.delta_json));
                    } catch (JSONException e) {
                        // Если невалидный JSON — кладем как строку
                        qItem.put("delta_json", qr.delta_json);
                    }
                } else {
                    qItem.put("delta_json", JSONObject.NULL);
                }
                queueArray.put(qItem);
            }
        }
        body.put("SyncQueue", queueArray);
        return body.toString();
    }

    // POST JSON на адрес из параметров с Basic-авторизацией
    private String postJson(String requestBody) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(normalizeAddress(address));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", basicAuth());
            OutputStream out = conn.getOutputStream();
            out.write(requestBody.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.close();
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED) throw new Exception("Сервер отклонил имя/пароль (HTTP 401)");
            if (code != HttpURLConnection.HTTP_OK) throw new Exception("HTTP код: " + code);
            return readStream(conn.getInputStream());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // Ответ: подтверждение + номер сессии; корректировка CALPARAM только в поле SyncTime
    private void handleResponse(CalParamRecord record, String response, SynchroListener listener) throws Exception {
        JSONObject json = new JSONObject(response);
        String status = firstNonEmpty(json, STATUS_KEYS);
        String session = firstNonEmpty(json, SESSION_KEYS);
        if (!status.isEmpty() && !isStatusOk(status)) {
            notifyError(listener, "Сервер отклонил обмен: " + status);
            return;
        }
        if (session.isEmpty()) {
            notifyError(listener, "Сервер не вернул номер сессии");
            return;
        }
        currentSession = session;
        String stamp = nowStamp();
        if (record.id != null) ManageSQLDatabase.getInstance(appContext).updateCalParamSyncTime(record.id, stamp);
        record.SyncTime = stamp;
    }

    // Парсит параметр acceptedqueueu из ответа сервера (кол-во принятых записей очереди)
    private int parseAcceptedQueue(String response) {
        try {
            JSONObject json = new JSONObject(response);
            return json.optInt(ACCEPTED_QUEUE_KEY, 0);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * Task 203: приём входящей QUEUE с сервера в память.
     * Запрашивает у сервера изменения, Made на других устройствах того же ведущего.
     * Результат возвращается как Map<String, List<SyncQueueRecord>>, сгруппированный по table_name.
     * Контакты (CONTACTS) из входящей очереди пропускаются — персональные данные.
     */
    private Map<String, List<SyncQueueRecord>> receiveIncomingQueue(SynchroListener listener) throws Exception {
        // Запрос на получение входящей очереди (тот же endpoint, специальный ContentType)
        JSONObject body = new JSONObject();
        body.put("ContentType", CONTENT_TYPE_SYNC_QUEUE);
        body.put("Action", "download");
        body.put("LastSyncDate", orNull(currentSession != null ? currentSession : ""));
        body.put("Updated", nowStamp());
        String response = postJson(body.toString());

        Map<String, List<SyncQueueRecord>> grouped = new HashMap<>();
        try {
            JSONObject json = new JSONObject(response);
            JSONArray incoming = json.optJSONArray("IncomingQueue");
            if (incoming == null) incoming = json.optJSONArray("Records");
            if (incoming != null) {
                for (int i = 0; i < incoming.length(); i++) {
                    JSONObject item = incoming.getJSONObject(i);
                    String tableName = item.optString("table_name", null);
                    // Контакты не принимаем — персональные данные (закон РФ)
                    if (tableName != null && tableName.equalsIgnoreCase("CONTACTS")) continue;

                    SyncQueueRecord rec = new SyncQueueRecord();
                    rec.id = item.optInt("id", -1);
                    if (item.isNull("id")) rec.id = null;
                    rec.created_at = item.optLong("created_at", 0);
                    if (item.isNull("created_at")) rec.created_at = null;
                    rec.table_name = tableName;
                    rec.record_id = item.optString("record_id", null);
                    if (item.isNull("record_id")) rec.record_id = null;
                    rec.operation = item.optString("operation", null);
                    if (item.isNull("operation")) rec.operation = null;
                    Object delta = item.opt("delta_json");
                    rec.delta_json = delta == null || item.isNull("delta_json")
                            ? null : delta.toString();

                    grouped.computeIfAbsent(rec.table_name, k -> new ArrayList<>()).add(rec);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "receiveIncomingQueue parse", e);
            // Не критично — возвращаем пустую карту
        }
        return grouped;
    }

    private void notifyIncomingQueue(final SynchroListener listener,
                                     final Map<String, List<SyncQueueRecord>> incomingQueue) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onIncomingQueueReceived(incomingQueue);
            }
        });
    }

    private String basicAuth() {
        String credentials = name + ":" + password;
        return "Basic " + Base64.encodeToString(credentials.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private String normalizeAddress(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Адрес сервера не задан");
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        return s;
    }

    private String readStream(InputStream in) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder buffer = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) buffer.append(line);
        reader.close();
        return buffer.toString();
    }

    private String firstNonEmpty(JSONObject json, String[] keys) {
        for (String key : keys) {
            String value = json.optString(key, "");
            if (!value.isEmpty()) return value;
        }
        return "";
    }

    private boolean isStatusOk(String status) {
        String s = status.trim().toLowerCase(Locale.US);
        return s.equals("ok") || s.equals("success") || s.equals("true") || s.startsWith("2");
    }

    private Object orNull(Object value) {
        return value != null ? value : JSONObject.NULL;
    }

    private String nowStamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    private void notifySuccess(final SynchroListener listener, final String session, final String message, final int acceptedCount) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onSyncSuccess(session, message, acceptedCount);
            }
        });
    }

    private void notifyError(final SynchroListener listener, final String message) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onSyncError(message);
            }
        });
    }
}