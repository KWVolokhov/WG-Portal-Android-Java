package com.example.calendar4.knowbase;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.example.calendar4.BaseScreenActivity;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.KnowbaseRecord;
import com.example.calendar4.R;

public class ViewKnowbaseActivity extends BaseScreenActivity {

    private static final SimpleDateFormat DISPLAY_DATE_TIME =
            new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault());

    private EditText editTextTitle;
    private EditText editTextCategory;
    private EditText editTextContent;
    private EditText editTextComment;
    private ImageButton btnEdit;
    private ImageButton btnCancel;

    private TextView textViewAuthor;
    private TextView textViewDateCreated;
    private TextView textViewLastUpdatedBy;
    private TextView textViewDateModified;

    private ManageSQLDatabase owerDb;
    private KnowbaseRecord currentRecord;
    private Integer knowbaseId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_knowbase);

        editTextTitle = findViewById(R.id.editTextTitle);
        editTextCategory = findViewById(R.id.editTextCategory);
        editTextContent = findViewById(R.id.editTextContent);
        editTextComment = findViewById(R.id.editTextComment);
        btnEdit = findViewById(R.id.btnEdit);
        btnCancel = findViewById(R.id.btnCancel);
        textViewAuthor = findViewById(R.id.textViewKnowbaseAuthor);
        textViewDateCreated = findViewById(R.id.textViewKnowbaseDateCreated);
        textViewLastUpdatedBy = findViewById(R.id.textViewKnowbaseLastUpdatedBy);
        textViewDateModified = findViewById(R.id.textViewKnowbaseDateModified);

        owerDb = ManageSQLDatabase.getInstance(this);

        knowbaseId = getIntent().getIntExtra("knowbaseId", -1);
        if (knowbaseId != -1) loadKnowbase(knowbaseId);

        // Все поля только для чтения
        editTextTitle.setEnabled(false);
        editTextTitle.setFocusable(false);
        editTextCategory.setEnabled(false);
        editTextCategory.setFocusable(false);
        editTextContent.setEnabled(false);
        editTextContent.setFocusable(false);
        editTextComment.setEnabled(false);
        editTextComment.setFocusable(false);

        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentRecord == null || currentRecord.id == null) {
                    Toast.makeText(ViewKnowbaseActivity.this, "Нет данных для редактирования", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent intent = new Intent(ViewKnowbaseActivity.this, EditKnowbaseActivity.class);
                intent.putExtra("knowbaseId", currentRecord.id);
                startActivityForResult(intent, 1);
            }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(Activity.RESULT_CANCELED);
                finish();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1 && resultCode == Activity.RESULT_OK) {
            // Перезагружаем запись после редактирования
            if (knowbaseId != null && knowbaseId != -1) {
                loadKnowbase(knowbaseId);
            }
        }
    }

    private void loadKnowbase(int id) {
        KnowbaseRecord[] records = owerDb.getKnowbases("");
        for (KnowbaseRecord record : records) {
            if (record.id != null && record.id == id) {
                currentRecord = record;
                populateFields();
                break;
            }
        }
    }

    private void populateFields() {
        if (currentRecord == null) return;

        if (currentRecord.Title != null) editTextTitle.setText(currentRecord.Title);
        if (currentRecord.Category != null) editTextCategory.setText(currentRecord.Category);
        if (currentRecord.Content != null) editTextContent.setText(currentRecord.Content);
        if (currentRecord.Comment != null) editTextComment.setText(currentRecord.Comment);

        if (currentRecord.AuthorName != null) textViewAuthor.setText(currentRecord.AuthorName);
        if (currentRecord.DateCreated != null) textViewDateCreated.setText(DISPLAY_DATE_TIME.format(currentRecord.DateCreated));
        if (currentRecord.LastUpdatedBy != null) textViewLastUpdatedBy.setText(currentRecord.LastUpdatedBy);
        if (currentRecord.DateModified != null) textViewDateModified.setText(DISPLAY_DATE_TIME.format(currentRecord.DateModified));
    }
}
