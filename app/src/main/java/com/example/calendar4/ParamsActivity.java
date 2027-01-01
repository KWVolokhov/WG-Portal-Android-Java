package com.example.calendar4;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.example.calendar4.localsql.HistorySQLManage;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.CalParamRecord;
import com.example.calendar4.records.SyncQueueRecord;
import com.example.calendar4.localsql.LivetypeSQLManage;
import com.example.calendar4.records.calPlanRecord;
import com.example.calendar4.records.livetypeRecord;
import com.example.calendar4.records.ContactRecord;
import com.example.calendar4.rcalendar.RussianHolidaysFetcher;

public class ParamsActivity extends BaseScreenActivity {
    // "Стартовая страница" picker: display labels -> stored values (CALPARAM.StartPage)
    private static final String[] START_PAGE_LABELS = {
            "Календарь", "Контакты", "Проекты", "Параметры", "Калькулятор", "СМС"
    };
    private static final String[] START_PAGE_VALUES = {
            CalParamRecord.START_PAGE_CALENDAR,
            CalParamRecord.START_PAGE_CONTACTS,
            CalParamRecord.START_PAGE_PROJECTS,
            CalParamRecord.START_PAGE_PARAMS,
            CalParamRecord.START_PAGE_CALC,
            CalParamRecord.START_PAGE_SMS
    };

    private Spinner spinnerVedushii;
    private Spinner spinnerStartPage;
    private Spinner spinnerButton1;
    private Spinner spinnerButton2;
    private Spinner spinnerButton3;
    private Spinner spinnerButton4;
    private Spinner spinnerButton5;
    private Spinner spinnerButton6;
    private EditText editTextAddress;
    private EditText editTextName;
    private EditText editTextPassword;
    private EditText editTextHeight;       // Task 54: Рост, см
    private EditText editTextWeight;       // Task 54: Вес, кг
    private EditText editTextAge;          // Task 54: Возраст, лет
    private EditText editTextAttachFolder; // Task 100: папка вложений
    private EditText editTextDBName;       // Task 100: название базы
    private ImageButton btnOK;
    private ImageButton btnCancel;
    private Button btnSync;                // Task 143: запуск синхронизации с сервером
    private Button btnUpdateCalendar;      // Task 196: обновление производственного календаря
    private Button btnClearTable;          // Task 201: очистка таблицы в локальной БД
    private TextView textViewSyncServerCount; // Task 206: кол-во изменений от сервера
    private TextView textViewLastSyncDate;    // Task 206: дата последней синхронизации

    private ManageSQLDatabase owerDb;
    private CalParamRecord currentRecord;

    // Список таблиц SQLite для очистки (статически из ConstantsSQLDb.java)
    private static final String[] DB_TABLES = {
            "CALPLAN", "HISTORY", "NOTEPLAN", "HEALTHPLAN",
            "LIVETYPE", "CLASSIFICATOR", "CALPARAM", "HOLIDAYS",
            "CONTACTS", "SMSCALPLAN", "KNOWBASE", "SYNC_QUEUE"
    };

    // Contacts for the "Ведущий" picker (display text and identifier)
    private final ArrayList<String> contactLabels = new ArrayList<>();
    private final ArrayList<String> contactIds = new ArrayList<>();

    // Types of life activity ("Типы жизнедеятельности") for the 5 quick buttons
    // (display text and числовой id записи LIVETYPE - only the id is stored in CALPARAM)
    private final ArrayList<String> livetypeLabels = new ArrayList<>();
    private final ArrayList<Integer> livetypeIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_params);

        // Initialize views
        spinnerVedushii = findViewById(R.id.spinnerVedushii);
        spinnerStartPage = findViewById(R.id.spinnerStartPage);
        spinnerButton1 = findViewById(R.id.spinnerButton1);
        spinnerButton2 = findViewById(R.id.spinnerButton2);
        spinnerButton3 = findViewById(R.id.spinnerButton3);
        spinnerButton4 = findViewById(R.id.spinnerButton4);
        spinnerButton5 = findViewById(R.id.spinnerButton5);
        spinnerButton6 = findViewById(R.id.spinnerButton6);
        editTextAddress = findViewById(R.id.editTextAddress);
        editTextName = findViewById(R.id.editTextName);
        editTextPassword = findViewById(R.id.editTextPassword);
        editTextHeight = findViewById(R.id.editTextHeight);
        editTextWeight = findViewById(R.id.editTextWeight);
        editTextAge = findViewById(R.id.editTextAge);
        editTextAttachFolder = findViewById(R.id.editTextAttachFolder);
        editTextDBName = findViewById(R.id.editTextDBName);
        btnOK = findViewById(R.id.btnOK);
        btnCancel = findViewById(R.id.btnCancel);
        btnSync = findViewById(R.id.btnSync);
        btnUpdateCalendar = findViewById(R.id.btnUpdateCalendar);
        btnClearTable = findViewById(R.id.btnClearTable);
        textViewSyncServerCount = findViewById(R.id.textViewSyncServerCount);
        textViewLastSyncDate = findViewById(R.id.textViewLastSyncDate);

        // Initialize database and load current parameters
        // owerDb = new ManageSQLDatabase(this);
		owerDb = ManageSQLDatabase.getInstance(this);
        currentRecord = owerDb.getCalParam();

        loadContacts();
        loadLivetypes();

        // Populate "Ведущий" with the saved contact (if any)
        if (currentRecord != null) {
            setupVedushiiSpinner(currentRecord.Vedushii);
        } else {
            setupVedushiiSpinner(null);
        }

        fillParamFields();

        // Populate "Стартовая страница" (default = Календарь when not set yet)
        setupStartPageSpinner(currentRecord != null ? currentRecord.StartPage : null);

        // Populate the 5 quick buttons from the "Типы жизнедеятельности" reference
        // (stored value = числовой id записи LIVETYPE; default = предустановки 1..5)
        setupButtonSpinner(spinnerButton1, currentRecord != null ? currentRecord.Button1Id : null, CalParamRecord.DEFAULT_BUTTON1_ID);
        setupButtonSpinner(spinnerButton2, currentRecord != null ? currentRecord.Button2Id : null, CalParamRecord.DEFAULT_BUTTON2_ID);
        setupButtonSpinner(spinnerButton3, currentRecord != null ? currentRecord.Button3Id : null, CalParamRecord.DEFAULT_BUTTON3_ID);
        setupButtonSpinner(spinnerButton4, currentRecord != null ? currentRecord.Button4Id : null, CalParamRecord.DEFAULT_BUTTON4_ID);
        setupButtonSpinner(spinnerButton5, currentRecord != null ? currentRecord.Button5Id : null, CalParamRecord.DEFAULT_BUTTON5_ID);
        setupButtonSpinner(spinnerButton6, currentRecord != null ? currentRecord.Button6Id : null, CalParamRecord.DEFAULT_BUTTON6_ID);
        // OK button click handler
        btnOK.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Get values from form
                String address = editTextAddress.getText().toString().trim();
                String name = editTextName.getText().toString().trim();
                String password = editTextPassword.getText().toString().trim();

                // Task 54/100: числовые параметры и параметры хранения вложений
                int height = parseIntOrDefault(editTextHeight, CalParamRecord.DEFAULT_HEIGHT);
                int weight = parseIntOrDefault(editTextWeight, CalParamRecord.DEFAULT_WEIGHT);
                int age = parseIntOrDefault(editTextAge, CalParamRecord.DEFAULT_AGE);
                String attachFolder = editTextAttachFolder.getText().toString().trim();
                String dbName = editTextDBName.getText().toString().trim();

                // Create or update CalParamRecord
                if (currentRecord == null) {
                    currentRecord = new CalParamRecord(address, name, password);
                } else {
                    currentRecord.Address = address;
                    currentRecord.Name = name;
                    currentRecord.Password = password;
                }

                // Task 54/100: сохранить новые параметры
                currentRecord.Height = height;
                currentRecord.Weight = weight;
                currentRecord.Age = age;
                currentRecord.AttachFolder = attachFolder.isEmpty() ? CalParamRecord.DEFAULT_ATTACH_FOLDER : attachFolder;
                currentRecord.DBName = dbName.isEmpty() ? CalParamRecord.DEFAULT_DB_NAME : dbName;

                // Save the chosen "Ведущий"
                int vi = spinnerVedushii.getSelectedItemPosition();
                if (vi > 0) {
                    currentRecord.Vedushii = contactLabels.get(vi);
                    currentRecord.VedushiiID = contactIds.get(vi);
                } else {
                    currentRecord.Vedushii = null;
                    currentRecord.VedushiiID = null;
                }

                // Save the chosen "Стартовая страница" (default = Календарь)
                int sp = spinnerStartPage.getSelectedItemPosition();
                currentRecord.StartPage = (sp >= 0 && sp < START_PAGE_VALUES.length)
                        ? START_PAGE_VALUES[sp] : CalParamRecord.START_PAGE_CALENDAR;

                // Save the chosen quick buttons (only the числовой id записи LIVETYPE is stored)
                currentRecord.Button1Id = selectedButtonId(spinnerButton1);
                currentRecord.Button2Id = selectedButtonId(spinnerButton2);
                currentRecord.Button3Id = selectedButtonId(spinnerButton3);
                currentRecord.Button4Id = selectedButtonId(spinnerButton4);
                currentRecord.Button5Id = selectedButtonId(spinnerButton5);
                currentRecord.Button6Id = selectedButtonId(spinnerButton6);
                // Keep the static author fields (used by all record screens) in sync
                ManageSQLDatabase.AuthorName = currentRecord.Vedushii;
                ManageSQLDatabase.AuthorID = currentRecord.VedushiiID;

                // Save to database
                owerDb.upsertCalParam(currentRecord);

                // Return result to MainActivity
                Intent resultIntent = new Intent();
                setResult(Activity.RESULT_OK, resultIntent);
                finish();
            }
        });

        // Cancel button click handler
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(Activity.RESULT_CANCELED);
                finish();
            }
        });

        // Task 143: кнопка «Синхронизовать» — обмен CalParamRecord с сервером
        // Task 204: на кнопке синхронизации показываем количество изменений в очереди
        btnSync.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startSync();
            }
        });
        // Task 204: обновляем текст на кнопке синхронизации с количеством записей SYNC_QUEUE
        updateSyncButtonText();
        updateSyncInfoTexts();

        // Task 196: кнопка «Обновить Календарь» — очистка и пересчет производственного календаря
        btnUpdateCalendar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showUpdateCalendarDialog();
            }
        });

        // Task 201: кнопка «Очистить в БД таблицу...» — выбор таблицы и подтверждение удаления всех данных
        btnClearTable.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showClearTableDialog();
            }
        });
    }

    // Task 196: диалог ввода года с значением по умолчанию = текущий год
    private void showUpdateCalendarDialog() {
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        final EditText input = new EditText(this);
        input.setText(String.valueOf(currentYear));
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(this)
                .setTitle("Обновить производственный календарь")
                .setMessage("Введите год для очистки и пересчета:")
                .setView(input)
                .setPositiveButton("ОК", (dialog, which) -> {
                    String yearStr = input.getText().toString().trim();
                    int year;
                    try {
                        year = Integer.parseInt(yearStr);
                    } catch (NumberFormatException e) {
                        Toast.makeText(ParamsActivity.this, "Некорректный год", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    updateCalendarForYear(year);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    // Task 196: очистка HOLIDAYS за год и пересчет производственного календаря с интернета
    private void updateCalendarForYear(final int year) {
        // 1. Очищаем производственный календарь за указанный год в локальном хранилище
        owerDb.deleteHolidays("RUS", year);

        // 2. Загружаем производственный календарь с интернета
        RussianHolidaysFetcher fetcher = new RussianHolidaysFetcher();
        fetcher.fetchHolidaysForYear(year, new RussianHolidaysFetcher.HolidaysFetchListener() {
            @Override
            public void onHolidaysFetched(Map<String, String> holidaysByType) {
                // Сохраняем в БД
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                java.util.ArrayList<com.example.calendar4.records.holidayRecord> records = new java.util.ArrayList<>();
                for (Map.Entry<String, String> entry : holidaysByType.entrySet()) {
                    try {
                        java.util.Date date = sdf.parse(entry.getKey());
                        String type = entry.getValue();
                        String name;
                        switch (type) {
                            case com.example.calendar4.records.holidayRecord.TYPE_SHORTDAY:
                                name = "Сокращённый день";
                                break;
                            case com.example.calendar4.records.holidayRecord.TYPE_WORKDAY:
                                name = "Рабочий день (перенос)";
                                break;
                            default:
                                name = "Праздник";
                                break;
                        }
                        records.add(new com.example.calendar4.records.holidayRecord("RUS", date, name, type));
                    } catch (Exception ignored) { }
                }
                if (!records.isEmpty()) {
                    com.example.calendar4.records.holidayRecord[] arr = records.toArray(new com.example.calendar4.records.holidayRecord[0]);
                    owerDb.upsertHolidays("RUS", year, arr);
                }
                ParamsActivity.this.runOnUiThread(() ->
                        Toast.makeText(ParamsActivity.this,
                                "Производственный календарь за " + year + " обновлен: " + records.size() + " дней",
                                Toast.LENGTH_LONG).show());
            }

            @Override
            public void onError(String error) {
                ParamsActivity.this.runOnUiThread(() ->
                        Toast.makeText(ParamsActivity.this,
                                "Ошибка обновления производственного календаря: " + error,
                                Toast.LENGTH_LONG).show());
            }
        });
    }

    // Заполнение полей формы из текущей записи параметров (или умолчаний, Tasks 54/100)
    private void fillParamFields() {
        if (currentRecord == null) {
            editTextHeight.setText(String.valueOf(CalParamRecord.DEFAULT_HEIGHT));
            editTextWeight.setText(String.valueOf(CalParamRecord.DEFAULT_WEIGHT));
            editTextAge.setText(String.valueOf(CalParamRecord.DEFAULT_AGE));
            editTextAttachFolder.setText(CalParamRecord.DEFAULT_ATTACH_FOLDER);
            editTextDBName.setText(CalParamRecord.DEFAULT_DB_NAME);
            return;
        }
        if (currentRecord.Address != null) editTextAddress.setText(currentRecord.Address);
        if (currentRecord.Name != null) editTextName.setText(currentRecord.Name);
        if (currentRecord.Password != null) editTextPassword.setText(currentRecord.Password);
        editTextHeight.setText(String.valueOf(currentRecord.Height));
        editTextWeight.setText(String.valueOf(currentRecord.Weight));
        editTextAge.setText(String.valueOf(currentRecord.Age));
        editTextAttachFolder.setText(currentRecord.AttachFolder);
        editTextDBName.setText(currentRecord.DBName);
    }

    // Task 143: обмен CalParamRecord с сервером (POST JSON, Basic-autorizatsiia)
    private void startSync() {
        String address = editTextAddress.getText().toString().trim();
        String name = editTextName.getText().toString().trim();
        String password = editTextPassword.getText().toString().trim();
        if (address.isEmpty()) {
            Toast.makeText(this, "Укажите адрес сервера", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentRecord == null) currentRecord = new CalParamRecord();
        currentRecord.Address = address;
        currentRecord.Name = name;
        currentRecord.Password = password;
        owerDb.upsertCalParam(currentRecord);
        currentRecord = owerDb.getCalParam();
        SynchroCal synchro = new SynchroCal(this, address, name, password);
        synchro.synchronize(currentRecord, new SynchroCal.SynchroListener() {
            @Override
            public void onSyncSuccess(String session, String message, int acceptedCount) {
                currentRecord = owerDb.getCalParam();
                // Task 206: сохранить кол-во изменений от сервера в CALPARAM
                if (currentRecord != null && currentRecord.id != null) {
                    currentRecord.SyncServerCount = acceptedCount;
                    owerDb.updateCalParamSyncServerCount(currentRecord.id, acceptedCount);
                }
                // Task 205: записать в HISTORY об успешной синхронизации
                calPlanRecord history = new calPlanRecord();
                history.Form = "History";
                history.Okdate = new Date();
                history.Name = "Синхронизация успешна";
                history.StartDate = new Date();
                history.AuthorName = ManageSQLDatabase.AuthorName;
                history.AuthorID = ManageSQLDatabase.AuthorID;
                new HistorySQLManage(owerDb.getWritableDatabase()).upsertHistory(history);
                // Обновить отображение информации о синхронизации (счетчик в кнопке очистился, SyncTime/SyncServerCount обновились)
                currentRecord = owerDb.getCalParam();
                updateSyncButtonText();
                updateSyncInfoTexts();
                Toast.makeText(ParamsActivity.this, message + " (сессия " + session + ")", Toast.LENGTH_LONG).show();
            }

            @Override
            public void onSyncError(String error) {
                // Task 205: записать в HISTORY об ошибке синхронизации
                calPlanRecord history = new calPlanRecord();
                history.Form = "History";
                history.Okdate = new Date();
                history.Name = "Синхронизация не успешна";
                history.StartDate = new Date();
                history.AuthorName = ManageSQLDatabase.AuthorName;
                history.AuthorID = ManageSQLDatabase.AuthorID;
                new HistorySQLManage(owerDb.getWritableDatabase()).upsertHistory(history);
                Toast.makeText(ParamsActivity.this, error, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onIncomingQueueReceived(Map<String, List<SyncQueueRecord>> incomingQueue) {
                // Task 203: разбор входящей QUEUE по таблицам из памяти (Map)
                // incomingQueue: ключ = table_name, значение = список SyncQueueRecord
                if (incomingQueue == null || incomingQueue.isEmpty()) return;

                StringBuilder summary = new StringBuilder();
                for (Map.Entry<String, List<SyncQueueRecord>> entry : incomingQueue.entrySet()) {
                    String tableName = entry.getKey();
                    List<SyncQueueRecord> records = entry.getValue();
                    summary.append(tableName).append(": ").append(records.size()).append(" записей; ");

                    // Цикл разбора по таблицам из памяти
                    for (SyncQueueRecord rec : records) {
                        // Здесь можно применить дельту к соответствующей локальной таблице
                        // (записи уже в памяти, не в таблице SYNC_QUEUE)
                        // Пример: rec.table_name, rec.record_id, rec.operation, rec.delta_json
                    }
                }
                ParamsActivity.this.runOnUiThread(() ->
                        Toast.makeText(ParamsActivity.this,
                                "Принято входящей QUEUE: " + summary.toString(),
                                Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Task 206: счётчик накопленных изменений обновляем динамически при каждом показе экрана
        if (owerDb != null) {
            updateSyncButtonText();
            updateSyncInfoTexts();
        }
    }

    @Override
    public void onBackPressed() {
        // As start page (launched instead of MainActivity): system "Back" closes the app.
        // The internal "X" button above still returns to MainActivity via finish().
        if (getIntent().getBooleanExtra(CalParamRecord.EXTRA_IS_START_PAGE, false)) {
            finishAndRemoveTask();
        } else {
            super.onBackPressed();
        }
    }

    private void loadContacts() {
        contactLabels.add("");
        contactIds.add(null);
        ContactRecord[] contacts = owerDb.getContacts("");
        if (contacts != null) {
            for (ContactRecord c : contacts) {
                StringBuilder sb = new StringBuilder();
                if (c.Surname != null) sb.append(c.Surname).append(" ");
                if (c.FirstName != null) sb.append(c.FirstName);
                if (sb.toString().trim().isEmpty()) continue;
                contactLabels.add(sb.toString().trim());
                contactIds.add(c.EntryID != null ? c.EntryID
                        : (c.id != null ? String.valueOf(c.id) : null));
            }
        }
    }

    private void setupVedushiiSpinner(String current) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, contactLabels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerVedushii.setAdapter(adapter);
        int idx = current != null ? contactLabels.indexOf(current) : -1;
        spinnerVedushii.setSelection(idx >= 0 ? idx : 0);
    }

    private void setupStartPageSpinner(String current) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, START_PAGE_LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStartPage.setAdapter(adapter);
        int idx = 0; // По умолчанию "Календарь" (MainActivity)
        if (current != null) {
            for (int i = 0; i < START_PAGE_VALUES.length; i++) {
                if (current.equals(START_PAGE_VALUES[i])) {
                    idx = i;
                    break;
                }
            }
        }
        spinnerStartPage.setSelection(idx);
    }

    /** Loads the "Типы жизнедеятельности" reference for the quick buttons (id + name). */
    private void loadLivetypes() {
        livetypeLabels.clear();
        livetypeIds.clear();
        try {
            LivetypeSQLManage livetypeDb = new LivetypeSQLManage(owerDb.getWritableDatabase());
            livetypeRecord[] records = livetypeDb.getAllLivetype("");
            if (records != null) {
                for (livetypeRecord r : records) {
                    if (r.id == null) continue;
                    String label = (r.Name != null && !r.Name.trim().isEmpty()) ? r.Name.trim() : "(без названия)";
                    livetypeLabels.add(label);
                    livetypeIds.add(r.id);
                }
            }
        } catch (Exception e) {
            // Non-fatal: without the reference the spinners stay empty
        }
    }

    /** Fills one quick-button spinner with the LIVETYPE names and selects the saved id (or the default). */
    private void setupButtonSpinner(Spinner spinner, Integer currentId, int defaultId) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, livetypeLabels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        int target = currentId != null ? currentId : defaultId;
        int idx = livetypeIds.indexOf(target);
        spinner.setSelection(idx >= 0 ? idx : 0);
    }

    /** Returns the числовой id LIVETYPE selected in the given quick-button spinner (or null). */
    private Integer selectedButtonId(Spinner spinner) {
        int pos = spinner.getSelectedItemPosition();
        if (pos >= 0 && pos < livetypeIds.size()) return livetypeIds.get(pos);
        return null;
    }

    /** Parses a numeric field; returns the default when the value is empty or invalid (Task 54). */
    private int parseIntOrDefault(EditText edit, int defaultValue) {
        try {
            return Integer.parseInt(edit.getText().toString().trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    // Task 201: диалог выбора таблицы SQLite для очистки
    private void showClearTableDialog() {
        if (DB_TABLES == null || DB_TABLES.length == 0) return;
        int checkedItem = 0;
        // Формируем список с именами таблиц и количеством записей в скобках
        String[] items = new String[DB_TABLES.length];
        for (int i = 0; i < DB_TABLES.length; i++) {
            int count = owerDb != null ? owerDb.getRecCount(DB_TABLES[i]) : -1;
            items[i] = DB_TABLES[i] + " (" + (count >= 0 ? count : "?") + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Выберите таблицу для очистки")
                .setSingleChoiceItems(items, checkedItem, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        String tableName = DB_TABLES[which];
                        showClearTableConfirmDialog(tableName);
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    // Task 201: диалог подтверждения удаления всех данных из выбранной таблицы
    private void showClearTableConfirmDialog(final String tableName) {
        int count = owerDb != null ? owerDb.getRecCount(tableName) : -1;
        String countStr = count >= 0 ? String.valueOf(count) : "?";
        new AlertDialog.Builder(this)
                .setTitle("Подтверждение удаления")
                .setMessage("Удалить все данные из таблицы " + tableName + " (" + countStr + " записей)?")
                .setPositiveButton("Да", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        clearTable(tableName);
                    }
                })
                .setNegativeButton("Нет", null)
                .show();
    }

    // Task 201: физическое удаление всех данных из указанной таблицы SQLite
    private void clearTable(String tableName) {
        if (tableName == null || tableName.isEmpty() || owerDb == null) return;
        try {
            owerDb.getWritableDatabase().execSQL("DELETE FROM " + tableName);
            Toast.makeText(ParamsActivity.this,
                    "Все данные из таблицы " + tableName + " удалены", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(ParamsActivity.this,
                    "Ошибка очистки таблицы " + tableName + ": " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }


    // Task 204: метод обновления текста на кнопке синхронизации
    private void updateSyncButtonText() {
        if (owerDb == null) return;
        int syncQueueSize = owerDb.getRecCount("SYNC_QUEUE");
        String buttonText = "Синхронизовать" + "\n" + "Накоплено изменений - " + syncQueueSize;
        btnSync.setText(buttonText);
    }

    // Task 206: обновление под кнопкой информации о синхронизации (из CALPARAM: SyncServerCount, SyncTime)
    private void updateSyncInfoTexts() {
        if (owerDb == null || currentRecord == null) return;
        if (textViewSyncServerCount != null) {
            int count = currentRecord.SyncServerCount != null ? currentRecord.SyncServerCount : 0;
            textViewSyncServerCount.setText("Прислано изменений сервером - " + count);
        }
        if (textViewLastSyncDate != null) {
            String syncTime = currentRecord.SyncTime != null ? currentRecord.SyncTime : "ещё не было";
            textViewLastSyncDate.setText("Дата последней синхронизации: " + syncTime);
        }
    }
}