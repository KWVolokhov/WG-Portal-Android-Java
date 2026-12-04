package com.example.calendar4.health;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.example.calendar4.BaseScreenActivity;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.MessageListItem;
import com.example.calendar4.InfoFieldView;
import com.example.calendar4.localsql.HealthSQLManage;
import com.example.calendar4.localsql.LivetypeSQLManage;
import com.example.calendar4.records.calPlanRecord;
import com.example.calendar4.records.healthPlanRecord;
import com.example.calendar4.records.livetypeRecord;
import com.example.calendar4.R;

/**
 * Day Health screen: shows HEALTHPLAN records (Form=HealthEat / HealthDrink / HealthSport)
 * for a concrete day. List looks like the projects/contacts list (rows with edit/delete)
 * plus a search field that filters by name when 3+ characters are typed.
 * Header: "&lt;дата&gt; Health" (left) + "Add" + Back ImageButton (right-most).
 */
public class HealthActivity extends BaseScreenActivity {

    private ListView listViewHealth;
    private EditText editTextFilter;
    private TextView textViewHealthTotal;
    private TextView headerTitle;
    private ImageButton btnManGraph;
    private ImageButton btnNew;
    private ImageButton btnBack;

    private HealthSQLManage healthDb;
    private ArrayAdapter<healthPlanRecord> adapter;
    private ArrayList<healthPlanRecord> records;
    private Date day;
    // Task 172: Form -> имя иконки drawable (из поля Icon справочника LIVETYPE), заполняется в reload()
    private Map<String,String> healthFormIconMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_health);

        listViewHealth = findViewById(R.id.listViewHealth);
        editTextFilter = findViewById(R.id.editTextHealthFilter);
        textViewHealthTotal = findViewById(R.id.textViewHealthTotal);
        headerTitle = findViewById(R.id.headerTitle);
        btnManGraph = findViewById(R.id.btnManGraph);
        btnNew = findViewById(R.id.btnNew);
        btnBack = findViewById(R.id.btnBack);

        day = (Date) getIntent().getSerializableExtra("healthDate");
        if (day == null) day = new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        headerTitle.setText(sdf.format(day) + " Health");

        // Reuse the already existing connection to the database
        healthDb = new HealthSQLManage(ManageSQLDatabase.getInstance(this).getWritableDatabase());
        records = new ArrayList<>();

        adapter = new ArrayAdapter<healthPlanRecord>(this, 0, records) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                MessageListItem row;
                if (convertView instanceof MessageListItem) {
                    row = (MessageListItem) convertView;
                } else {
                    row = new MessageListItem(HealthActivity.this);
                }
                final healthPlanRecord record = getItem(position);
                row.setTopText(record.Name != null ? record.Name : "");
                // Task 145: вторая строка - время записи
                row.setMiddleText(recordTime(record));
                // Task 142: третья строка - поле Info, а если оно не заполнено - Комментарий
                row.setBottomText(shortBodyText(InfoFieldView.listText(record.BodyText, record.Comment)));
                // Task 173: иконка из поля Icon записи healthPlanRecord; если пусто — берем из справочника LIVETYPE (старая логика)
                String iconName = (record.Icon != null && !record.Icon.isEmpty()) ? record.Icon : healthFormIconMap.get(record.Form);
                row.setTypeIcon(MessageListItem.resolveListIcon(HealthActivity.this, iconName, iconForForm(record.Form)));
                row.setOnEditClickListener(v -> openEdit(record));
                row.setOnDeleteClickListener(v -> confirmDelete(record));
                row.setPosition(position);
                return row;
            }
        };
        listViewHealth.setAdapter(adapter);
        listViewHealth.setOnItemClickListener(null);

        reload();

        // Search by name: 3+ characters filter the list
        editTextFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                reload();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnNew.setOnClickListener(v -> chooseTypeAndAdd());
        btnManGraph.setOnClickListener(v -> openManGraph());
        btnBack.setOnClickListener(v -> finish());
    }

    private void reload() {
        records.clear();
        String filter = editTextFilter != null ? editTextFilter.getText().toString().trim() : "";
        healthPlanRecord[] arr = healthDb.getHealthByDate(day, filter);
        if (arr != null) {
            for (healthPlanRecord r : arr) {
                if (r != null) records.add(r);
            }
        }
        // Task 172: загружаем из справочника LIVETYPE соответствие Form -> имя иконки (поля Icon)
        healthFormIconMap.clear();
        try {
            LivetypeSQLManage ltDb = new LivetypeSQLManage(ManageSQLDatabase.getInstance(this).getWritableDatabase());
            livetypeRecord[] all = ltDb.getAllLivetype("");
            if (all != null) {
                for (livetypeRecord lr : all) {
                    if (lr != null && lr.Form != null) healthFormIconMap.put(lr.Form, lr.Icon);
                }
            }
        } catch (Exception ignored) {
            // Не críticaльно: иконки по типам останутся стандартными
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        updateDayTotals();
    }

    // Task 149: "Итог: Xкг, Yл, Zкалл" - сумма за день по конкретным формам:
    // вес еды (FoodWeight), объем питья (DrinkValue), калории (Kallory).
    // Итог считается по всем записям дня (без учета фильтра списка);
    // пустые значения считаются нулём.
    private void updateDayTotals() {
        if (textViewHealthTotal == null) return;
        healthPlanRecord[] all = healthDb.getHealthByDate(day, "");
        double foodWeight = 0;
        double drinkValue = 0;
        int kallory = 0;
        if (all != null) {
            for (healthPlanRecord r : all) {
                if (r == null) continue;
                if (r.FoodWeight != null) foodWeight += r.FoodWeight;
                if (r.DrinkValue != null) drinkValue += r.DrinkValue;
                if (r.Kallory != null) kallory += r.Kallory;
            }
        }
        textViewHealthTotal.setText("Итог: " + formatDecimal(foodWeight) + "кг, "
                + formatDecimal(drinkValue) + "л, " + kallory + "калл");
    }

    // Task 149: формат дробного значения не более чем с 2 знаками после запятой.
    private String formatDecimal(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (rounded == Math.floor(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.getDefault(), "%.2f", rounded);
    }

    private void openEdit(healthPlanRecord record) {
        if (record == null) return;
        Intent intent = new Intent(this, activityForForm(record.Form));
        intent.putExtra("activeDate", day);
        intent.putExtra("healthForm", record.Form);
        intent.putExtra("calPlanRecord", HealthSQLManage.toCalPlan(record));
        startActivityForResult(intent, 1);
    }

    private void confirmDelete(final healthPlanRecord record) {
        if (record == null || record.id == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Удалить")
                .setMessage("Удалить запись? (" + (record.Name != null ? record.Name : "") + ")")
                .setPositiveButton("Ок", (d, w) -> {
                    healthDb.deleteHealth(record.id);
                    reload();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseTypeAndAdd() {
        // Task 186: выбор из справочника LIVETYPE (почти все значения), а не из фиксированных типов.
        final ArrayList<livetypeRecord> typeList = new ArrayList<>();
        try {
            LivetypeSQLManage ltDb = new LivetypeSQLManage(ManageSQLDatabase.getInstance(this).getWritableDatabase());
            livetypeRecord[] all = ltDb.getAllLivetype("");
            if (all != null)
                for (livetypeRecord lr : all)
                    if (lr != null && lr.Name != null && !lr.Name.trim().isEmpty())
                        typeList.add(lr);
        } catch (Exception ignored) {
        }
        if (typeList.isEmpty()) {
            Toast.makeText(this, "Справочник типов жизнедеятельности пуст. Добавьте типы на экране \"Типы жизнедеятельности\".", Toast.LENGTH_LONG).show();
            return;
        }
        final int n = typeList.size();
        final String[] names = new String[n];
        for (int i = 0; i < n; i++) names[i] = typeList.get(i).Name;
        new AlertDialog.Builder(this)
                .setTitle("Добавить запись здоровья")
                .setItems(names, (d, which) -> {
                    livetypeRecord typeRecord = typeList.get(which);
                    if (typeRecord == null) return;
                    // Копируем поля из выбранной записи справочника LIVETYPE в новую Health-запись
                    // (общий механизм HealthOperations, тот же, что у кнопок MainActivity).
                    healthPlanRecord record = HealthOperations.buildRecordFromLivetype(
                            typeRecord,
                            ManageSQLDatabase.AuthorID, ManageSQLDatabase.AuthorName,
                            new Date(), day);
                    Intent intent = new Intent(HealthActivity.this, HealthEditActivity.class);
                    intent.putExtra("activeDate", day);
                    intent.putExtra("healthForm", typeRecord.Form != null ? typeRecord.Form : "HealthEat");
                    intent.putExtra("calPlanRecord", HealthSQLManage.toCalPlan(record));
                    startActivityForResult(intent, 1);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openManGraph() {
        Intent intent = new Intent(this, HealthManDiagramActivity.class);
        intent.putExtra("healthDate", day);
        startActivity(intent);
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                calPlanRecord record = (calPlanRecord) data.getSerializableExtra("calPlanRecord");
                if (record != null) {
                    healthDb.upsertHealth(record);
                }
            }
            reload();
        }
    }

    private int iconForForm(String form) {
        if ("HealthEat".equals(form)) return R.drawable.ic_burger;
        if ("HealthDrink".equals(form)) return R.drawable.ic_coffee;
        if ("HealthSport".equals(form)) return R.drawable.ic_pedometer;
        if ("HealthStress".equals(form)) return R.drawable.ic_stress;
        if ("HealthJoy".equals(form)) return R.drawable.ic_joy;
        return R.drawable.ic_type_note;
    }

    /** Task 40: все Health-формы правятся одним объединённым редактором HealthEditActivity. */
    private Class<?> activityForForm(String form) {
        return HealthEditActivity.class;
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

    /** Task 145: время записи здоровья (Okdate со временем, иначе StartDate) для 2-й строки списка. */
    private String recordTime(healthPlanRecord record) {
        if (record == null) return "";
        Date d = record.Okdate != null ? record.Okdate : record.StartDate;
        if (d == null) return "";
        return new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(d);
    }
}
