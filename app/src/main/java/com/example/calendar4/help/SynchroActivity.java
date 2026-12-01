package com.example.calendar4.help;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.calendar4.R;

/**
 * Заглушка раздела Help "Синхронизация".
 * Открывается из HelpActivity. Реализуется позже (обмен с сервером, SynchroCal).
 */
public class SynchroActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_synchro);

        TextView headerTitle = findViewById(R.id.headerTitle);
        headerTitle.setText("Синхронизация");

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }
}