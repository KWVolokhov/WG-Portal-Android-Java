package com.example.calendar4;

import androidx.annotation.NonNull;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import android.os.Build;

import android.Manifest;
import android.content.pm.PackageManager;
import android.telephony.TelephonyManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.calendar4.health.HealthActivity;
import com.example.calendar4.health.HealthEditActivity;
import com.example.calendar4.health.LivetypeActivity;
import com.example.calendar4.health.Pedometer;
import com.example.calendar4.history.HistoryActivity;
import com.example.calendar4.history.HistoryEditActivity;
import com.example.calendar4.msg.SmsActivity;
import com.example.calendar4.project.BaseCalPlanEditActivity;
import com.example.calendar4.project.ProjectsActivity;
import com.example.calendar4.project.TaskActivity;
import com.example.calendar4.rcalendar.RussianCalendarView;
import com.example.calendar4.rcalendar.RussianHolidaysFetcher;
import com.example.calendar4.rcalendar.RussianHolidaysLoader;
import com.example.calendar4.records.CalParamRecord;
import com.example.calendar4.records.ContactRecord;
import com.example.calendar4.records.calPlanRecord;
import com.example.calendar4.contact.ContactsActivity;
import com.example.calendar4.localsql.ManageSQLDatabase;


public class MainActivity extends BaseScreenActivity {
    ListView mainListView;
    public static ManageSQLDatabase owerDb = null;
    //CalendarView mainCalendar;
    RussianCalendarView russianCalendar;
    calPlanRecord[] activRecordS = null;
    private ArrayAdapter<calPlanRecord> mainListAdapter;
    public RussianHolidaysFetcher holidaysFetcher;

    // ===== Real pedometer (Task 29): управление вынесено в отдельный класс Pedometer =====
    private Pedometer pedometer;
    Date startDate;

    // ===== Modern Activity Result API (replaces deprecated startActivityForResult) =====
    // Launcher for the shared edit screens (old requestCode=1)
    private final ActivityResultLauncher<Intent> inputCalPlanLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    // Get calPlanRecord from the edit screen
                    calPlanRecord record = (calPlanRecord) result.getData().getSerializableExtra("calPlanRecord");
                    if (record != null && owerDb != null) {
                        owerDb.upsertCalPlan(record);
                        refreshListView();
                        Toast.makeText(MainActivity.this, "Запись сохранена: " + record.Name, Toast.LENGTH_SHORT).show();
                    }
                } else if (result.getResultCode() == Activity.RESULT_CANCELED) {
                    Toast.makeText(MainActivity.this, "Отменено", Toast.LENGTH_SHORT).show();
                }
            });

    // Task 133: контакты/проекты/параметры запускаются лаунчерами (стартовая страница),
    // остальные пункты меню открывает BaseScreenActivity через startActivity.
    private final ActivityResultLauncher<Intent> contactsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            });

    private final ActivityResultLauncher<Intent> paramsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            });

    private final ActivityResultLauncher<Intent> projectsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            });
    private final ActivityResultLauncher<Intent> calcLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            });
    private final ActivityResultLauncher<Intent> smsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            });
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Task 134: HardcoreCrashHandler ставится в WGPortalApp.onCreate - CrashActivity при падении любого Activity

        setContentView(R.layout.activity_main);

        //savedInstanceState.windowActionBar = true;
        //windowNoTitle = false;

        mainListView = findViewById(R.id.listView1);
        //=============Старт
        russianCalendar = findViewById(R.id.calendarView1);
        russianCalendar.setOnDateSelectedListener(date -> {
            Calendar cal = Calendar.getInstance();
            cal.setTime(date);
            // Refresh list view when date changes
            refreshListView();
        });

        // Fetch holidays for current year
        //fetchRussianHolidays();

        initMainListView();

        // Set active date to today
        russianCalendar.activeDate = Calendar.getInstance().getTime();
        startDate = russianCalendar.activeDate;

        // Initialize database and load records for today
        //owerDb = new ManageSQLDatabase(this); //OLD code
        if (owerDb == null) owerDb = ManageSQLDatabase.getInstance(this);
        SQLiteDatabase classDb = owerDb.getWritableDatabase();
        owerDb.onCreate(classDb);

        // Auto-register this device as a contact and set up "Ведущий" at startup
        ensureDeviceContactOnStart();

        // Load and display records for today
        refreshListView();

        // Fetch holidays for current year
        RussianHolidaysLoader.fetch(this);

        // Open the configured start page (except Календарь/MainActivity)
        openStartPageIfNeeded();

    }
    /**
     * Task 26: opens the "Стартовая страница" chosen in Параметры.
     * null/"Calendar" keeps this MainActivity (default). After reinstall the
     * database is empty, so the app always starts from MainActivity.
     */
    private void openStartPageIfNeeded() {
        try {
            if (owerDb == null) return;
            CalParamRecord param = owerDb.getCalParam();
            if (param == null || param.StartPage == null || param.StartPage.isEmpty()) return;

            switch (param.StartPage) {
                case CalParamRecord.START_PAGE_CONTACTS:
                    contactsLauncher.launch(startPageIntent(new Intent(this, ContactsActivity.class)));
                    break;
                case CalParamRecord.START_PAGE_PROJECTS:
                    projectsLauncher.launch(startPageIntent(new Intent(this, ProjectsActivity.class)));
                    break;
                case CalParamRecord.START_PAGE_PARAMS:
                    paramsLauncher.launch(startPageIntent(new Intent(this, ParamsActivity.class)));
                    break;
                case CalParamRecord.START_PAGE_CALC:
                    calcLauncher.launch(startPageIntent(new Intent(this, CaclActivity.class)));
                    break;
                case CalParamRecord.START_PAGE_SMS:
                    smsLauncher.launch(startPageIntent(new Intent(this, SmsActivity.class)));
                    break;
            }
            // START_PAGE_CALENDAR (or anything else) -> stay on MainActivity
        } catch (Exception e) {
            // Never break the app start because of the startup page logic
        }
    }

    /** Marks an activity opened as the app start page (system "Back" closes the app then). */
    private Intent startPageIntent(Intent intent) {
        intent.putExtra(CalParamRecord.EXTRA_IS_START_PAGE, true);
        return intent;
    }

    /**
     * Recalculate the day list from the CALPLAN table every time this screen is shown again.
     * This covers both the OK button in activity_input_cal_plan and the Back button in
     * activity_contacts, as well as any other screen returning to MainActivity.
     */
    @Override
    protected void onResume() {
        super.onResume();
        // Task 37: icons of the 5 quick buttons may have changed in Параметры /
        // Типы жизнедеятельности since MainActivity was paused.
        MainQuickButtons.refreshIcons(this);
        // Если текущая дата ушла от даты старта устанавливаем в календаре текущую
        if(russianCalendar != null){
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
            String dateCurOnlyString = dateFormat.format(Calendar.getInstance().getTime());
            String dateKeepOnlyString = dateFormat.format(startDate);
            if(!dateKeepOnlyString.equals(dateCurOnlyString)){
                russianCalendar.activeDate = Calendar.getInstance().getTime();
                russianCalendar.currentDate = Calendar.getInstance().getTime();
                startDate = russianCalendar.activeDate;
                russianCalendar.goToToday();
            }
            if (owerDb != null) refreshListView();
        }
        // Task 167: гарантируем загрузку производственного календаря текущего года
        // (повторная попытка 1 раз за запуск, если данные ещё не получены)
        RussianHolidaysLoader.ensureCurrentYearLoaded(this);
    }

    // ===================== Startup device registration =====================
    private static final int REQUEST_PHONE_STATE = 100;
    // Задача 109: разрешение ACTIVITY_RECOGNITION обязательно на Android 10+ (targetSdk 30+),
    // иначе TYPE_STEP_COUNTER не отдаёт данные (на BV5300 шаги показывали 0).
    private static final int REQUEST_ACTIVITY_RECOGNITION = 101;
    private Integer pendingPedometerRecordId; // запись HealthSport, ждущая выдачи разрешения

    // Checks permission; if granted registers the device, otherwise asks the user.
    private void ensureDeviceContactOnStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED) {
            ensureDeviceContact();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_PHONE_STATE}, REQUEST_PHONE_STATE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PHONE_STATE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                ensureDeviceContact();
            }
        }
        // Задача 109: после выдачи ACTIVITY_RECOGNITION запускаем отложенный шагомер.
        if (requestCode == REQUEST_ACTIVITY_RECOGNITION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (pendingPedometerRecordId != null) {
                    startPedometer(pendingPedometerRecordId);
                }
            } else {
                Toast.makeText(this, "Без разрешения 'Физическая активность' шагомер работать не будет", Toast.LENGTH_LONG).show();
            }
            pendingPedometerRecordId = null;
        }
    }

    /** Задача 109: запускает шагомер, запросив разрешение ACTIVITY_RECOGNITION на Android 10+. */
    void startPedometer(Integer recordId) {
        if (pedometer == null) {
            pedometer = new Pedometer(this, owerDb.getWritableDatabase());
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                == PackageManager.PERMISSION_GRANTED) {
            pedometer.start(recordId);
        } else {
            pendingPedometerRecordId = recordId;
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACTIVITY_RECOGNITION},
                    REQUEST_ACTIVITY_RECOGNITION);
        }
    }

    // Registers the device as a CONTACT (Surname="Etot", FirstName="Phone") if not present,
    // then sets the "Ведущий" param if it is still empty.
    private void ensureDeviceContact() {
        try {
            if (owerDb == null) return;

            String phone = getDevicePhoneDigits();
            String model = getDeviceModel();

            ContactRecord contact = (phone != null) ? owerDb.getContactByPhone(phone) : null;
            // If a number is unavailable, look for the device record by Surname+FirstName
            if (contact == null) contact = owerDb.getContactBySurnameFirstName("Etot", "Phone");

            if (contact == null) {
                ContactRecord rec = new ContactRecord("Etot", "Phone", model, phone);
                rec.DateCreated = new Date();
                owerDb.upsertContact(rec);   // inserts, no duplicates (single device record)
            } else if (phone != null && (contact.Phone == null || contact.Phone.trim().isEmpty())) {
                // Номер стал доступен позже - дописываем его в уже созданную запись устройства
                contact.Phone = phone;
                owerDb.upsertContact(contact);
            }

            // Fetch the device record again to make sure it is present
            contact = (phone != null) ? owerDb.getContactByPhone(phone) : null;
            if (contact == null) contact = owerDb.getContactBySurnameFirstName("Etot", "Phone");
            if (contact == null) return;

            CalParamRecord param = owerDb.getCalParam();
            if (param == null) param = new CalParamRecord();
            boolean changed = false;
            if (param.Vedushii == null || param.Vedushii.trim().isEmpty()) {
                StringBuilder sb = new StringBuilder();
                if (contact.Surname != null) sb.append(contact.Surname).append(" ");
                if (contact.FirstName != null) sb.append(contact.FirstName);
                param.Vedushii = sb.toString().trim();
                param.VedushiiID = contact.EntryID != null ? contact.EntryID
                        : (contact.id != null ? String.valueOf(contact.id) : null);
                changed = true;
            }
            if (changed) {
                owerDb.upsertCalParam(param);
                // Keep the static author fields (used by all record screens) in sync
                ManageSQLDatabase.AuthorName = param.Vedushii;
                ManageSQLDatabase.AuthorID = param.VedushiiID;
            }
        } catch (Exception e) {
            // Non-fatal: ignore device auto-registration errors
        }
    }

    private String getDevicePhoneDigits() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (tm == null) return null;
            String line = null;
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_NUMBERS) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                // TODO: Consider calling
                //    ActivityCompat#requestPermissions
                // here to request the missing permissions, and then overriding
                //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
                //                                          int[] grantResults)
                // to handle the case where the user grants the permission. See the documentation
                // for ActivityCompat#requestPermissions for more details.
                line = tm.getLine1Number();
            }
            if (line == null) return null;
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < line.length() && digits.length() < 10; i++) {
                char ch = line.charAt(i);
                if (Character.isDigit(ch)) digits.append(ch);
            }
            // Take the last 10 digits (drops country code if present)
            if (digits.length() > 10) digits.delete(0, digits.length() - 10);
            return digits.length() == 10 ? digits.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String getDeviceModel() {
        String model = Build.MODEL;
        return (model == null || model.trim().isEmpty()) ? null : model.trim();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (holidaysFetcher != null) {
            holidaysFetcher.shutdown();
        }
        // Task 44: при завершении приложения шагомер автоматически выключается,
        // обновляется связанная запись HealthSport и в Историю пишется, что шагомер выключен.
        if (pedometer != null) {
            pedometer.stop();
        }
    }
    // Task 133: меню (onCreateOptionsMenu/onOptionsItemSelected) наследуется из BaseScreenActivity

    private void initMainListView(){ //Заполнение листа
        // Rows use MessageListItem: [text lines] [type icon 48dp] [Edit/Delete buttons]
        ArrayList<calPlanRecord> items = new ArrayList<>();
        mainListAdapter = new ArrayAdapter<calPlanRecord>(this, 0, items) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                MessageListItem row;
                if (convertView instanceof MessageListItem) {
                    row = (MessageListItem) convertView;
                } else {
                    row = new MessageListItem(MainActivity.this);
                }
                final calPlanRecord record = getItem(position);
                if (record != null) {
                    // First line = Name, second line = first line / first 20 chars of BodyText
                    row.setTopText(record.Name != null ? record.Name : "");
                    // Task 142: вторая строка - поле Info, а если оно не заполнено - Комментарий
                    row.setBottomText(shortBodyText(InfoFieldView.listText(record.BodyText, record.Comment)));
                    // Type icon: Project/Task/Request get the state-aware status icon (Task 36),
                    // other forms use their fixed form icons
                    if ("Project".equals(record.Form) || "Task".equals(record.Form) || "Request".equals(record.Form)) {
                        row.setTypeIcon(StatusIconFactory.getStatusDrawable(
                                MainActivity.this, record.Form, record.StatusID, record.Status));
                    } else {
                        row.setTypeIcon(typeIconForForm(record.Form));
                    }
                    row.setOnEditClickListener(v -> editCalPlan(record));
                    row.setOnDeleteClickListener(v -> confirmDeleteCalPlan(record));
                }
                row.setPosition(position);
                return row;
            }
        };
        mainListView.setAdapter(mainListAdapter);
        // Editing/deleting is done via the row buttons
        mainListView.setOnItemClickListener(null);
    }

    // Second text line: first line of BodyText or no more than 20 characters
    private String shortBodyText(String bodyText) {
        if (bodyText == null) return "";
        String text = bodyText.trim();
        int newline = text.indexOf('\n');
        if (newline >= 0) text = text.substring(0, newline).trim();
        if (text.length() > 20) text = text.substring(0, 20);
        return text;
    }

    private int typeIconForForm(String form) {
        if (form == null) return R.drawable.ic_type_project;
        switch (form) {
            case "Project":     return R.drawable.ic_type_project;
            case "Note":        return R.drawable.ic_type_note;
            case "Remember":    return R.drawable.ic_type_remember;
            case "Task":        return R.drawable.ic_type_task;
            case "History":     return R.drawable.ic_type_history;
            case "HealthEat":   return R.drawable.ic_type_health_eat;
            case "HealthDrink": return R.drawable.ic_type_health_drink;
            case "HealthSport": return R.drawable.ic_type_health_sport;
            default:            return R.drawable.ic_type_project;
        }
    }

    private void editCalPlan(calPlanRecord record) {
        if (record == null) return;
        Intent intent = new Intent(this, activityClassFor(record.Form));
        intent.putExtra("activeDate", russianCalendar.activeDate);
        intent.putExtra("calPlanRecord", record);
        // Task 35/36: from the day list, Project/Task/Request cards keep the
        // restricted "Проекты/Задачи/Заявка на автоматизацию" Form picker.
        if ("Project".equals(record.Form) || "Task".equals(record.Form) || "Request".equals(record.Form)) {
            intent.putExtra(BaseCalPlanEditActivity.EXTRA_PROJECTS_FORM_MODE, true);
        }
        inputCalPlanLauncher.launch(intent);
    }

    /** Routes to the correct edit screen depending on the record Form. */
    private Class<?> activityClassFor(String form) {
        if (form == null) return InputCalPlanActivity.class;
        switch (form) {
            case "Note":        return NoteActivity.class;
            case "Remember":    return RememberActivity.class;
            case "Task":        return TaskActivity.class;
            case "History":     return HistoryEditActivity.class;
            // Task 40: все Health-формы (включая HealthStress/HealthJoy) правятся
            // объединённым редактором HealthEditActivity.
            case "HealthEat":
            case "HealthDrink":
            case "HealthSport":
            case "HealthStress":
            case "HealthJoy":   return HealthEditActivity.class;
            default:            return InputCalPlanActivity.class;
        }
    }

    /** Opens the day History screen (list of CALPLAN Form=History for the active date). */
    public void openHistory(View view) {
        Intent intent = new Intent(this, HistoryActivity.class);
        intent.putExtra("historyDate", russianCalendar.activeDate);
        startActivity(intent);
    }

    /** Opens the day Health screen (list of HealthEat/HealthDrink/HealthSport for the active date). */
    public void openHealth(View view) {
        Intent intent = new Intent(this, HealthActivity.class);
        intent.putExtra("healthDate", russianCalendar.activeDate);
        startActivity(intent);
    }

    private void confirmDeleteCalPlan(final calPlanRecord record) {
        if (record == null || record.id == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Удалить")
                .setMessage("Удалить запись? (" + (record.Name != null ? record.Name : "") + ")")
                .setPositiveButton("Ок", (d, w) -> {
                    owerDb.deleteCalPlanRecord(record);
                    refreshListView();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Приоритет форм для сортировки списка MainActivity (Task 174). */
    private static int formPriority(String form) {
        if (form == null) return 99;
        switch (form) {
            case "Note":     return 1; // Заметки — первыми
            case "Remember": return 2; // Уведомления — вторыми
            case "Task":     return 3; // Задачи — третьими
            case "Project":  return 4; // Проекты — четвертыми
            case "Request":  return 5; // Заявки — пятыми
            default:         return 99; // прочие (не должны попадать, но на всякий случай)
        }
    }

    /** Приоритет статуса для сортировки внутри группы одинаковой Form (Task 188).
     *  Порядок: В работе, Тестирование, Выполнено, прочие в конце. */
    private static int statusPriority(calPlanRecord r) {
        if (r == null) return 99;
        String sid = r.StatusID;
        String st = r.Status;
        if ("Inwork".equals(sid) || "В работе".equals(st)) return 1;
        if ("Intest".equals(sid) || "Тестирование".equals(st)) return 2;
        if ("Done".equals(sid) || "Выполнено".equals(st)) return 3;
        return 99; // Draft, Canceled, Hold, null — в конце
    }

    void refreshListView() {
        if (russianCalendar != null && owerDb != null) {
            Date activeDate = russianCalendar.activeDate;
            if (activeDate != null) {
                activRecordS = owerDb.getDayRecords(activeDate);
                mainListAdapter.clear();
                if (activRecordS != null) {
                    // Собираем видимые записи, сортируем: сначала по приоритету формы,
                    // затем внутри группы — по статусу (В работе → Тестирование → Выполнено,
                    // прочие в конце), а внутри одного статуса — по названию по алфавиту
                    // (Task 174/188).
                    ArrayList<calPlanRecord> sorted = new ArrayList<>();
                    for (calPlanRecord record : activRecordS) {
                        // History is hidden, Health is hidden, and Project/Task drafts
                        // are not shown in the MainActivity day list
                        if (record != null && !shouldHideFromMainList(record)) {
                            sorted.add(record);
                        }
                    }
                    Collections.sort(sorted, new Comparator<calPlanRecord>() {
                        @Override
                        public int compare(calPlanRecord a, calPlanRecord b) {
                            int pa = formPriority(a.Form);
                            int pb = formPriority(b.Form);
                            if (pa != pb) return pa - pb;
                            // Task 188: внутри одной формы сортировка по статусу
                            int sa = statusPriority(a);
                            int sb = statusPriority(b);
                            if (sa != sb) return sa - sb;
                            String na = a.Name != null ? a.Name : "";
                            String nb = b.Name != null ? b.Name : "";
                            return na.compareToIgnoreCase(nb);
                        }
                    });
                    for (calPlanRecord record : sorted) {
                        mainListAdapter.add(record);
                    }
                }
                mainListAdapter.notifyDataSetChanged();
            }
        }
    }

    /**
     * Records that must NOT appear in the first MainActivity list:
     * History, Health (HealthEat/HealthDrink/HealthSport are shown on the Health screen),
     * and drafts (StatusID='Draft') of Projects and Tasks.
     */
    private boolean shouldHideFromMainList(calPlanRecord record) {
        if (record == null) return true;
        String form = record.Form;
        if (form == null) return false;
        if ("History".equals(form)) return true;
        if ("HealthEat".equals(form) || "HealthDrink".equals(form) || "HealthSport".equals(form)
                || "HealthStress".equals(form) || "HealthJoy".equals(form)) return true;
        // черновики проектов и задач
        return ("Project".equals(form) || "Task".equals(form)) && "Draft".equals(record.StatusID);
    }

    /** Task 114: кнопка Добавить - сначала диалог выбора типа, затем нужная карточка. */
    public void taskAdd(View view) {
        try {
            if (owerDb == null) owerDb = new ManageSQLDatabase(this);
            new AlertDialog.Builder(this)
                    .setTitle("Добавить")
                    .setItems(new String[]{"Проект", "Задача", "Заявка", "Заметка", "Напоминание"},
                            (d, which) -> openNewRecordDialog(which))
                    .setNegativeButton("Cancel", null)
                    .show();
        } catch(Exception err) {
            Toast.makeText(this, "Error: " + err.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Task 114: создаёт карточку выбранного типа (Проект/Задача/Заявка/Заметка/Напоминание). */
    private void openNewRecordDialog(int which) {
        Intent intent;
        switch (which) {
            case 0: // Проект
                intent = new Intent(MainActivity.this, InputCalPlanActivity.class);
                intent.putExtra("activeDate", russianCalendar.activeDate);
                intent.putExtra(BaseCalPlanEditActivity.EXTRA_PROJECTS_FORM_MODE, true);
                break;
            case 1: // Задача
                intent = new Intent(MainActivity.this, TaskActivity.class);
                intent.putExtra("activeDate", russianCalendar.activeDate);
                break;
            case 2: // Заявка
                intent = new Intent(MainActivity.this, InputCalPlanActivity.class);
                intent.putExtra("activeDate", russianCalendar.activeDate);
                intent.putExtra(BaseCalPlanEditActivity.EXTRA_PROJECTS_FORM_MODE, true);
                intent.putExtra(BaseCalPlanEditActivity.EXTRA_PRESELECT_FORM, "Request");
                break;
            case 3: // Заметка
                intent = new Intent(MainActivity.this, NoteActivity.class);
                intent.putExtra("activeDate", russianCalendar.activeDate);
                break;
            default: // Напоминание
                intent = new Intent(MainActivity.this, RememberActivity.class);
                intent.putExtra("activeDate", russianCalendar.activeDate);
                break;
        }
        inputCalPlanLauncher.launch(intent);
    }
    public void onQuickButtonClick(View view) {
        MainQuickButtons.handle(this, view);
    }
}
