package com.example.calendar4.health;

import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.example.calendar4.BaseScreenActivity;
import com.example.calendar4.localsql.HealthSQLManage;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.healthPlanRecord;
import com.example.calendar4.R;

/**
 * Task 195: экран \"Схема здоровья\" (HealthManDiagram).
 * Стиль как на HelpActivity: заголовок экрана + кнопка Назад, без поля поиска.
 * Титл программы: \"Календарный план\". Титл экрана: дата + \" Схема здоровья\".
 * Полноэкранная картинка ic_manschema. Тап по картинке показывает сумму Head за день.
 */
public class HealthManDiagramActivity extends BaseScreenActivity {

    private ImageButton btnBack;
    private TextView headerTitle;
    private TextView textViewTotal;
    private ImageView imageManSchema;

    private HealthSQLManage healthDb;
    private Date day;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_health_man_diagram);

        setTitle("Календарный план");

        headerTitle = findViewById(R.id.headerTitle);
        btnBack = findViewById(R.id.btnBack);
        textViewTotal = findViewById(R.id.textViewHealthTotal);
        imageManSchema = findViewById(R.id.imageManSchema);

        day = (Date) getIntent().getSerializableExtra("healthDate");
        if (day == null) day = new Date();

        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        headerTitle.setText(sdf.format(day) + " Схема здоровья");

        healthDb = new HealthSQLManage(ManageSQLDatabase.getInstance(this).getWritableDatabase());
        updateDayTotals();

        // Тап по картинке: пока только по голове (android:name=\"head\" в ic_manschema).
        // Показывает сумму воздействий за день по полю Head из healthPlanRecord.
        imageManSchema.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    int headSum = getHeadSumForDay(day);
                    Toast.makeText(HealthManDiagramActivity.this,
                            "Голова: сумма воздействий за день = " + headSum,
                            Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void updateDayTotals() {
        if (textViewTotal == null) return;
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
        textViewTotal.setText("Итог: " + formatDecimal(foodWeight) + "кг, "
                + formatDecimal(drinkValue) + "л, " + kallory + "калл");
    }

    private int getHeadSumForDay(Date date) {
        healthPlanRecord[] all = healthDb.getHealthByDate(date, "");
        int sum = 0;
        if (all != null) {
            for (healthPlanRecord r : all) {
                if (r != null && r.Head != null) sum += r.Head;
            }
        }
        return sum;
    }

    private String formatDecimal(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (rounded == Math.floor(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.getDefault(), "%.2f", rounded);
    }
}