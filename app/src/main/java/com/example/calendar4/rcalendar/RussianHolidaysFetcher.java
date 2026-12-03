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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.example.calendar4.records.holidayRecord;

public class RussianHolidaysFetcher {
    private static final String TAG = "RussianHolidaysFetcher";
	private static final String API_ISDAYOFF_YEAR = "https://isdayoff.ru/api/getdata?year=%d&cc=ru&pre=1";
	//https://calendar.kuzyak.in/api/calendar/2026/holidays		//но это только праздники, не подходит для производственного календаря совсем
	private static final String API_HTMLWEB_LIST = "https://htmlweb.ru/json/calendar/list?country=RU&type=1&d_from=%s&d_to=%s&perpage=200";
	/*
	Чтобы добиться результата его надо переделать
	Если вы хотите остаться на htmlweb.ru, замените URL веб-страницы на их реальный JSON-метод /json/calendar/month (вызывать по очереди для каждого месяца с 1 по 12) 
	или /json/calendar/daytype — только они учитывают переносы и сокращённые дни (0 — рабочий, 1 — выходной, 2 — сокращённый, 4 — перенос):
	*/
    // https://date.nager.at/api/v3/PublicHolidays/ — старый шлюз (только праздники, не подходит)
    // https://date.nager.at/api/v2/PublicHolidays/ — старый шлюз (только праздники, не подходит)
	
	// Новые шлюзы Task 194:
	// 1) isdayoff.ru — строка за год: 0=рабочий, 1=нерабочий, 2=сокращённый
	// 2) htmlweb.ru/json/calendar/list — JSON список дней за период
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

    public void fetchHolidaysForYear(int year, @NonNull HolidaysFetchListener listener) {
        executor.execute(() -> {
            Map<String, String> result = new LinkedHashMap<>();
            String[] apiUrls = buildApiUrls(year);
            int urlIndex = 0;

            while (urlIndex < apiUrls.length) {
                HttpURLConnection urlConnection = null;
                BufferedReader reader = null;
                try {
                    URL url = new URL(apiUrls[urlIndex]);
                    urlConnection = (HttpURLConnection) url.openConnection();
                    urlConnection.setRequestMethod("GET");
                    urlConnection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                    urlConnection.setReadTimeout(READ_TIMEOUT_MS);
                    urlConnection.connect();

                    int responseCode = urlConnection.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        if (urlConnection != null) urlConnection.disconnect();
                        urlIndex++;
                        continue;
                    }

                    reader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));
                    StringBuilder buffer = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        buffer.append(line);
                    }
                    String response = buffer.toString().trim();

                    Map<String, String> parsed;
                    if (urlIndex == 0) {
                        parsed = parseIsdayoffString(response, year);
                    } else {
                        parsed = parseHtmlwebJson(response);
                    }

                    if (parsed != null && !parsed.isEmpty()) {
                        result.putAll(parsed);
                        listener.onHolidaysFetched(result);
                        return;
                    }
                    urlIndex++;

                } catch (java.net.SocketTimeoutException e) {
                    Log.e(TAG, "Timeout on URL " + apiUrls[urlIndex], e);
                    if (urlConnection != null) urlConnection.disconnect();
                    urlIndex++;
                } catch (Exception e) {
                    Log.e(TAG, "Error fetching from " + apiUrls[urlIndex], e);
                    if (urlConnection != null) urlConnection.disconnect();
                    urlIndex++;
                } finally {
                    if (reader != null) {
                        try { reader.close(); } catch (Exception ignored) { }
                    }
                }
            }

            if (result.isEmpty()) {
                listener.onError("Не удалось загрузить производственный календарь (попробованы все шлюзы)");
            } else {
                listener.onHolidaysFetched(result);
            }
        });
    }

    private String[] buildApiUrls(int year) {
        String dateFrom = String.format("%04d-01-01", year);
        String dateTo = String.format("%04d-12-31", year);
        return new String[]{
                String.format(API_ISDAYOFF_YEAR, year),
                String.format(API_HTMLWEB_LIST, dateFrom, dateTo)
        };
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
            boolean isSat = (dayOfWeek == Calendar.SATURDAY);
            boolean isSun = (dayOfWeek == Calendar.SUNDAY);
            boolean isWeekday = !isSat && !isSun;

            String dateStr = String.format("%04d-%02d-%02d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH));

            switch (ch) {
                case '1':
                    if (isWeekday) {
                        result.put(dateStr, holidayRecord.TYPE_HOLIDAY);
                    }
                    break;
                case '2':
                    result.put(dateStr, holidayRecord.TYPE_SHORTDAY);
                    break;
                case '0':
                    if (isSat) {
                        result.put(dateStr, holidayRecord.TYPE_WORKDAY);
                    }
                    break;
            }
        }
        return result;
    }

    private Map<String, String> parseHtmlwebJson(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        if (json == null || json.isEmpty()) return result;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String date = obj.optString("date", "");
                if (date.isEmpty()) continue;
                int dayType = obj.optInt("daytype", -1);
                String type;
                switch (dayType) {
                    case 1:
                        type = holidayRecord.TYPE_HOLIDAY;
                        break;
                    case 2:
                        type = holidayRecord.TYPE_SHORTDAY;
                        break;
                    case 4:
                        type = holidayRecord.TYPE_WORKDAY;
                        break;
                    default:
                        continue;
                }
                if (holidayRecord.TYPE_HOLIDAY.equals(type)) {
                    try {
                        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                        java.util.Date d = sdf.parse(date);
                        java.util.Calendar c = java.util.Calendar.getInstance();
                        c.setTime(d);
                        int dow = c.get(java.util.Calendar.DAY_OF_WEEK);
                        if (dow == java.util.Calendar.SATURDAY || dow == java.util.Calendar.SUNDAY) {
                            continue;
                        }
                    } catch (Exception ignored) { }
                }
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
