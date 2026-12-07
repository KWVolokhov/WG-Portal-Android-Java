package com.example.calendar4.rcalendar;

import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.example.calendar4.records.holidayRecord;

public class RussianHolidaysFetcher {
    private static final String TAG = "RussianHolidaysFetcher";
	private static final String API_ISDAYOFF_YEAR = "https://isdayoff.ru/api/getdata?year=%d&cc=ru&pre=1";
	private static final String API_HTMLWEB_LIST = "https://htmlweb.ru/json/calendar/list?country=RU&type=1&d_from=%s&d_to=%s&perpage=200";
	
	/*
	1) Get isdayoff.ru — строка за год: 0=рабочий, 1=нерабочий, 2=сокращённый
	На выходе сразу последовательность от первого дня года до последнего (0 — рабочий, 1 — выходной, 2 — сокращённый, 100-некорректная дата)
	month и day — позволяют сузить выборку до конкретного месяца, вовращает 365 или 366 символов
	100 — ошибка в дате.
	101 — данные за указанный период ещё не найдены (например, календарь на далёкий будущий год ещё не опубликован).
	199 — внутренняя ошибка сервиса.
	Эти коды надо обработать отдельно, после обработки ответа 200, в теле вместо String365 будет String"101"
	2) htmlweb.ru/json/calendar/list — JSON список дней за период
	Чтобы добиться результата его надо переделать
	Если вы хотите остаться на htmlweb.ru, замените URL веб-страницы на их реальный JSON-метод /json/calendar/month (вызывать по очереди для каждого месяца с 1 по 12) 
	или /json/calendar/daytype — только они учитывают переносы и сокращённые дни (0 — рабочий, 1 — выходной, 2 — сокращённый, 4 — перенос):
	{
		"0": {
			"id": "123",
			"date": "2026-01-01",
			"day": "01",
			"month": "01",
			"year": "2026",
			"name": "Новый год",
			"type": "1",
			"country": "RU"
		},
		"1": {
			"id": "124",
			"date": "2026-01-02",
			"day": "02",
			"month": "01",
			"year": "2026",
			"name": "Новогодние каникулы",
			"type": "1",
			"country": "RU"
		},
		"limit": 19
	}
	*/

    private static final int CONNECT_TIMEOUT_MS = 30000; // 30 seconds — BV5300Plus может быть медленным
    private static final int READ_TIMEOUT_MS = 30000;    // 30 seconds
    private static final int MAX_RETRIES = 2;            // повтор при таймауте/сетевой ошибке
    private final ExecutorService executor;

    public interface HolidaysFetchListener {
        void onHolidaysFetched(Map<String, String> holidaysByType);

        void onError(String error);
    }

    public RussianHolidaysFetcher() {
        this.executor = Executors.newSingleThreadExecutor();
    }

    // ===== Метод 1: получение производственного календаря по API_ISDAYOFF_YEAR (isdayoff.ru) =====
    public void fetchIsdayoffYear(int year, @NonNull HolidaysFetchListener listener) {
        executor.execute(() -> {
            HttpURLConnection urlConnection = null;
            BufferedReader reader = null;
            try {
                URL url = new URL(String.format(API_ISDAYOFF_YEAR, year));
                urlConnection = (HttpURLConnection) url.openConnection();
                urlConnection.setRequestMethod("GET");
                urlConnection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                urlConnection.setReadTimeout(READ_TIMEOUT_MS);
                urlConnection.connect();

                int responseCode = urlConnection.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    listener.onError("isdayoff.ru: HTTP " + responseCode);
                    return;
                }

                reader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));
                StringBuilder buffer = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    buffer.append(line);
                }
                String response = buffer.toString().trim();

                // Проверка на ошибки сервиса: "101" — данные ещё не найдены, "199" — внутренняя ошибка
                if ("101".equals(response) || "199".equals(response)) {
                    listener.onError("isdayoff.ru: ошибка сервиса код " + response);
                    return;
                }

                Map<String, String> parsed = parseIsdayoffString(response, year);
                if (parsed != null && !parsed.isEmpty()) {
                    listener.onHolidaysFetched(parsed);
                } else {
                    listener.onError("isdayoff.ru: пустой ответ");
                }
            } catch (java.net.SocketTimeoutException e) {
                Log.e(TAG, "Timeout on isdayoff.ru", e);
                listener.onError("isdayoff.ru: таймаут соединения");
            } catch (Exception e) {
                Log.e(TAG, "Error fetching from isdayoff.ru", e);
                listener.onError("isdayoff.ru: " + e.getMessage());
            } finally {
                if (reader != null) {
                    try { reader.close(); } catch (Exception ignored) { }
                }
                if (urlConnection != null) urlConnection.disconnect();
            }
        });
    }

    // ===== Метод 2: получение производственного календаря по API_HTMLWEB_LIST (htmlweb.ru) =====
    public void fetchHtmlwebList(int year, @NonNull HolidaysFetchListener listener) {
        executor.execute(() -> {
            HttpURLConnection urlConnection = null;
            BufferedReader reader = null;
            try {
                String dateFrom = String.format("%04d-01-01", year);
                String dateTo = String.format("%04d-12-31", year);
                URL url = new URL(String.format(API_HTMLWEB_LIST, dateFrom, dateTo));
                urlConnection = (HttpURLConnection) url.openConnection();
                urlConnection.setRequestMethod("GET");
                urlConnection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                urlConnection.setReadTimeout(READ_TIMEOUT_MS);
                urlConnection.connect();

                int responseCode = urlConnection.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    listener.onError("htmlweb.ru: HTTP " + responseCode);
                    return;
                }

                reader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));
                StringBuilder buffer = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    buffer.append(line);
                }
                String json = buffer.toString().trim();

                Map<String, String> parsed = parseHtmlwebJson(json);
                if (parsed != null && !parsed.isEmpty()) {
                    listener.onHolidaysFetched(parsed);
                } else {
                    listener.onError("htmlweb.ru: пустой ответ");
                }
            } catch (java.net.SocketTimeoutException e) {
                Log.e(TAG, "Timeout on htmlweb.ru", e);
                listener.onError("htmlweb.ru: таймаут соединения");
            } catch (Exception e) {
                Log.e(TAG, "Error fetching from htmlweb.ru", e);
                listener.onError("htmlweb.ru: " + e.getMessage());
            } finally {
                if (reader != null) {
                    try { reader.close(); } catch (Exception ignored) { }
                }
                if (urlConnection != null) urlConnection.disconnect();
            }
        });
    }

    // ===== Универсальный метод: пробует isdayoff.ru, затем htmlweb.ru =====
    public void fetchHolidaysForYear(int year, @NonNull HolidaysFetchListener listener) {
        fetchIsdayoffYear(year, new HolidaysFetchListener() {
            @Override
            public void onHolidaysFetched(Map<String, String> holidays) {
                listener.onHolidaysFetched(holidays);
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "isdayoff.ru неудачен: " + error + ", пробуем htmlweb.ru");
                fetchHtmlwebList(year, listener);
            }
        });
    }

    private Map<String, String> parseIsdayoffString(String data, int year) {
        Map<String, String> result = new LinkedHashMap<>();
        if (data == null || data.isEmpty()) return result;

        Calendar cal = Calendar.getInstance();
        cal.set(year, Calendar.JANUARY, 1);
        int daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR);

        for (int i = 0; i < Math.min(data.length(), daysInYear); i++) {
            char ch = data.charAt(i);
            cal.set(Calendar.DAY_OF_YEAR, i + 1);
            int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
            boolean isWeekEnd = (dayOfWeek == Calendar.SATURDAY) || (dayOfWeek == Calendar.SUNDAY);
            String dateStr = String.format("%04d-%02d-%02d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH));

            switch (ch) {
                case '1':   //Выходной
                    if (!isWeekEnd) result.put(dateStr, holidayRecord.TYPE_HOLIDAY);
                    break;
                case '2':   //Сокращенный
                    result.put(dateStr, holidayRecord.TYPE_SHORTDAY);
                    break;
                case '0':   //Рабочий
                    if (isWeekEnd) result.put(dateStr, holidayRecord.TYPE_WORKDAY);
                    break;
            }
        }
        return result;
    }

    private Map<String, String> parseHtmlwebJson(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        if (json == null || json.isEmpty()) return result;
        try {
            // htmlweb.ru возвращает JSONObject с числовыми ключами "0", "1", ... и ключом "limit"
            JSONObject root = new JSONObject(json);
            Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if ("limit".equals(key)) continue;
                JSONObject obj = root.getJSONObject(key);
                String date = obj.optString("date", "");
                if (date.isEmpty()) continue;
                String typeStr = obj.optString("type", "");
                String type;
                switch (typeStr) {
                    case "0":
                        type = holidayRecord.TYPE_WORKDAY;
                        break;
                    case "1":
                        type = holidayRecord.TYPE_HOLIDAY;
                        break;
                    case "2":
                        type = holidayRecord.TYPE_SHORTDAY;
                        break;
                    case "4":   //то же самое, что и 0 перенос от сюда выходного
                        type = holidayRecord.TYPE_WORKDAY;
                        break;
                    default:
                        continue;
                }
                try {
                    java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                    java.util.Date d = sdf.parse(date);
                    java.util.Calendar c = java.util.Calendar.getInstance();
                    c.setTime(d);
                    int dayOfWeek = c.get(java.util.Calendar.DAY_OF_WEEK);
                    boolean isWeekEnd = (dayOfWeek == Calendar.SATURDAY) || (dayOfWeek == Calendar.SUNDAY);
                    if(isWeekEnd && type == holidayRecord.TYPE_HOLIDAY) continue; // Праздники, попавшие на сб/вс
                    if(!isWeekEnd && type == holidayRecord.TYPE_WORKDAY) continue; // Рабочие, попавшие на пн/пт
                } catch (Exception ignored) { }
                result.put(date, type);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing htmlweb JSON", e);
        }
        return result;
    }

    // Task 144: годы для загрузки — текущий; с 1 сентября добавляется следующий год
    public static ArrayList<Integer> yearsToFetch() {
        ArrayList<Integer> years = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        years.add(cal.get(Calendar.YEAR));
        if (cal.get(Calendar.MONTH) >= Calendar.SEPTEMBER) years.add(cal.get(Calendar.YEAR) + 1);
        return years;
    }

    // Task 144: загрузка за все нужные годы, слушатель получает объединённый набор один раз
    public void fetchHolidaysForYears(@NonNull final HolidaysFetchListener listener) {
        fetchYears(yearsToFetch(), 0, new LinkedHashMap<>(), listener, 0);
    }

    // Последовательная загрузка по списку лет на однопоточном executor.
    // При ошибке одного года продолжает следующий, сообщает об ошибке только если все годы провалились.
    private void fetchYears(final ArrayList<Integer> years, final int index, final Map<String, String> collected, final HolidaysFetchListener listener, int failedCount) {
        if (index >= years.size()) {
            if (listener != null) {
                if (failedCount == years.size()) {
                    listener.onError("Не удалось загрузить производственный календарь ни за один год");
                } else if (collected.isEmpty() && failedCount > 0) {
                    listener.onError("Частичная ошибка загрузки производственного календаря");
                } else {
                    listener.onHolidaysFetched(collected);
                }
            }
            return;
        }
        fetchHolidaysForYear(years.get(index), new HolidaysFetchListener() {
            @Override
            public void onHolidaysFetched(Map<String, String> holidays) {
                collected.putAll(holidays);
                fetchYears(years, index + 1, collected, listener, failedCount);
            }

            @Override
            public void onError(String error) {
                fetchYears(years, index + 1, collected, listener, failedCount + 1);
            }
        });
    }

    public void shutdown() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }

}
