package com.example.calendar4.localsql;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.calendar4.records.ContactRecord;
import com.example.calendar4.records.calPlanRecord;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.Date;

// Класс сделан для хранения следов вносимых изменений с последнего раза синхронизации с сервером,
// а также заполнение History
public class TrackSQLManage {

    public static void saveAndTrackDiff(SQLiteDatabase db, String tableName, String idColumn, String recordId, ContentValues newValues) {
        db.beginTransaction();
        try {
            // 1. Читаем текущую (старую) строку из базы
            Cursor cursor = db.query(tableName, null, idColumn + " = ?", new String[]{recordId}, null, null, null);

            JSONObject deltaJson = new JSONObject();
            String operation;

            if (cursor != null && cursor.moveToFirst()) {
                // ЗАПИСЬ СУЩЕСТВУЕТ -> ЭТО UPDATE
                operation = "UPDATE";
                for (String key : newValues.keySet()) {
                    // ID поля не отслеживаем — изменения ID не пишут в SYNC_QUEUE
                    if (key.equals(idColumn)) continue;
                    Object newVal = newValues.get(key);
                    int colIndex = cursor.getColumnIndex(key);

                    if (colIndex != -1 && isValueChanged(cursor, colIndex, newVal)) {
                        deltaJson.put(key, newVal == null ? JSONObject.NULL : newVal);
                    }
                }
                cursor.close();

                // Если реально ни одно поле не поменялось — ничего не делаем и не тратим трафик!
                if (deltaJson.length() == 0) {
                    db.setTransactionSuccessful();
                    return;
                }

                db.update(tableName, newValues, idColumn + " = ?", new String[]{recordId});

            } else {
                // ЗАПИСИ НЕТ -> ЭТО INSERT (пишем все поля)
                if (cursor != null) cursor.close();
                operation = "INSERT";
                for (String key : newValues.keySet()) {
                    Object val = newValues.get(key);
                    deltaJson.put(key, val == null ? JSONObject.NULL : val);
                }
                long newRowId = db.insert(tableName, null, newValues);
                if (newRowId != -1) {
                    recordId = String.valueOf(newRowId);
                }
            }

            // 2. Пишем готовую дельту в очередь синхронизации
            ContentValues logValues = new ContentValues();
            logValues.put("created_at", System.currentTimeMillis());
            logValues.put("table_name", tableName);
            logValues.put("record_id", recordId);
            logValues.put("operation", operation);
            logValues.put("delta_json", deltaJson.toString());
            db.insert("sync_queue", null, logValues);

            db.setTransactionSuccessful();
        } catch (JSONException e) {
            throw new RuntimeException("Ошибка формирования JSON дельты", e);
        } finally {
            db.endTransaction();
        }
    }
    // Проверка, изменилось ли значение с учетом типов SQLite и NULL
    private static boolean isValueChanged(Cursor cursor, int colIndex, Object newVal) {
        if (cursor.isNull(colIndex)) return newVal != null;
        if (newVal == null) return true;
        String oldStr = cursor.getString(colIndex);
        return !oldStr.equals(String.valueOf(newVal));
    }
    /** Записать в HISTORY запись о действии над контактом (Form=History). */
    public static void addHistory(SQLiteDatabase db, String recName, String bodyText) {
        if (recName == null) return;
        calPlanRecord history = new calPlanRecord();
        history.Form = "History";
        history.Okdate = new Date();
        // History records must appear in the calendar list on the day the entry was made
        history.StartDate = new Date();
        history.AuthorName = ManageSQLDatabase.AuthorName;
        history.AuthorID = ManageSQLDatabase.AuthorID;
        //if (record.Surname != null) name.append(" ").append(record.Surname);
        //if (record.FirstName != null) name.append(" ").append(record.FirstName);
        history.Name = recName;
        if (bodyText != null && !bodyText.isEmpty()) history.BodyText = bodyText;
        // History is stored in its own HISTORY table
        new HistorySQLManage(db).upsertHistory(history);
    }
}
