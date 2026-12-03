package com.example.calendar4.help;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import com.example.calendar4.R;

/**
 * Task 147: экран "Help Справочник" (пункт меню над "Параметры").
 * Список экранов с руководством. Нажатие на элемент списка открывает
 * SpotlightActivity с тем же текстом подсказки, что и кнопка Help
 * в BaseScreenActivity (EXTRA_HELP_TEXT = имя класса Activity).
 */
public class HelpActivity extends AppCompatActivity {

    private ListView listViewHealth;
    private EditText editTextFilter;
    private TextView headerTitle;
    private ImageButton btnBack;

    private final ArrayList<String> allItems = new ArrayList<>();
    // Russian display name -> class simple name (used by SpotlightActivity via EXTRA_HELP_TEXT)
    private final Map<String, String> itemToClassName = new HashMap<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        listViewHealth = findViewById(R.id.listViewHealth);
        editTextFilter = findViewById(R.id.editTextFilter);
        headerTitle = findViewById(R.id.headerTitle);
        btnBack = findViewById(R.id.btnBack);

        headerTitle.setText("Help Справочник");

        // Заполняем список + сопоставление Russian-названия с именем класса Activity.
        addItem("Календарный план", "MainActivity");
        addItem("Контакты", "ContactsActivity");
        addItem("Редактирование контакта", "EditContactActivity");
        addItem("Калькулятор", "CaclActivity");
        addItem("Типы жизнедеятельности", "LivetypeActivity");
        addItem("Редактирование типа жизнедеятельности", "LivetypeEditActivity");
        addItem("Здоровье", "HealthActivity");
        addItem("Питание (Здоровье)", "HealthEatActivity");
        addItem("Питьё (Здоровье)", "HealthDrinkActivity");
        addItem("Спорт (Здоровье)", "HealthSportActivity");
        addItem("Задача", "TaskActivity");
        addItem("Проекты и задачи", "ProjectsActivity");
        addItem("СМС", "SmsActivity");
        addItem("СМС Чат", "SmsChatActivity");
        addItem("СМС Просмотр", "SmsViewActivity");
        addItem("Параметры", "ParamsActivity");
        addItem("История", "HistoryActivity");
        addItem("Просмотр события истории", "HistoryEditActivity");
        addItem("Синхронизация", "SynchroActivity"); // раздел Help про синхронизацию

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, allItems);
        listViewHealth.setAdapter(adapter);

        // Нажатие на элемент списка -> открыть SpotlightActivity с руководством для этого экрана.
        listViewHealth.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String item = (String) parent.getItemAtPosition(position);
                String className = itemToClassName.get(item);
                if (className == null || className.isEmpty()) {
                    Toast.makeText(HelpActivity.this, "Руководство для этого раздела пока не доступно", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent intent = new Intent(HelpActivity.this, SpotlightActivity.class);
                intent.putExtra(SpotlightActivity.EXTRA_HELP_TEXT, className);
                startActivity(intent);
            }
        });

        // Фильтр списка: от 3 символов сужаем выборку (как на других экранах).
        editTextFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s != null ? s.toString().trim() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Кнопка "назад" крестиком - закрыть экран.
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                getOnBackPressedDispatcher().onBackPressed();
                //finish();
            }
        });
    }

    private void addItem(String displayName, String className) {
        allItems.add(displayName);
        itemToClassName.put(displayName, className);
    }

    /** Простая фильтрация по подстроке (без SQL). */
    private void applyFilter(String filter) {
        adapter.clear();
        if (filter.length() >= 3) {
            String lower = filter.toLowerCase();
            for (String item : allItems) {
                if (item.toLowerCase().contains(lower)) adapter.add(item);
            }
        } else {
            adapter.addAll(allItems);
        }
    }
}
