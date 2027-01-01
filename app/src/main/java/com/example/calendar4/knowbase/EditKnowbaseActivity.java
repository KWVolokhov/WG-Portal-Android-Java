package com.example.calendar4.knowbase;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

import com.example.calendar4.BaseScreenActivity;
import com.example.calendar4.localsql.KnowbaseSQLManage;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.KnowbaseRecord;
import com.example.calendar4.R;

public class EditKnowbaseActivity extends BaseScreenActivity {

    private static final SimpleDateFormat DISPLAY_DATE_TIME =
            new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault());

    private EditText editTextTitle;
    private EditText editTextCategory;
    private EditText editTextContent;
    private EditText editTextComment;
    private Spinner spinnerCategory;
    private ImageButton btnOK;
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
        setContentView(R.layout.activity_edit_knowbase);

        editTextTitle = findViewById(R.id.editTextTitle);
        editTextCategory = findViewById(R.id.editTextCategory);
        editTextContent = findViewById(R.id.editTextContent);
        editTextComment = findViewById(R.id.editTextComment);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        btnOK = findViewById(R.id.btnOK);
        btnCancel = findViewById(R.id.btnCancel);
        textViewAuthor = findViewById(R.id.textViewKnowbaseAuthor);
        textViewDateCreated = findViewById(R.id.textViewKnowbaseDateCreated);
        textViewLastUpdatedBy = findViewById(R.id.textViewKnowbaseLastUpdatedBy);
        textViewDateModified = findViewById(R.id.textViewKnowbaseDateModified);

        owerDb = ManageSQLDatabase.getInstance(this);

        setupCategorySpinner();

        knowbaseId = getIntent().getIntExtra("knowbaseId", -1);
        if (knowbaseId != -1) loadKnowbase(knowbaseId);
        else showNewKnowbaseDefaults();

        btnOK.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveKnowbase();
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

    private void setupCategorySpinner() {
        KnowbaseSQLManage kb = new KnowbaseSQLManage(owerDb.getReadableDatabase());
        String[] uniqueCats = kb.getUniqueCategories();
        ArrayList<String> items = new ArrayList<>();
        for (String c : uniqueCats) {
            items.add(c);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);

        spinnerCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = parent.getItemAtPosition(position).toString();
                editTextCategory.setText(selected);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void showNewKnowbaseDefaults() {
        if (ManageSQLDatabase.AuthorName != null) textViewAuthor.setText(ManageSQLDatabase.AuthorName);
        textViewDateCreated.setText(DISPLAY_DATE_TIME.format(new Date()));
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

    private void saveKnowbase() {
        String title = editTextTitle.getText().toString().trim();
        String category = editTextCategory.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        String comment = editTextComment.getText().toString().trim();

        if (title.isEmpty()) {
            Toast.makeText(this, "Введите название", Toast.LENGTH_SHORT).show();
            return;
        }

        if (currentRecord == null) {
            currentRecord = new KnowbaseRecord(title, category, content, comment);
            currentRecord.DateCreated = new Date();
            currentRecord.AuthorID = ManageSQLDatabase.AuthorID;
            currentRecord.AuthorName = ManageSQLDatabase.AuthorName;
        } else {
            currentRecord.Title = title;
            currentRecord.Category = category;
            currentRecord.Content = content;
            currentRecord.Comment = comment;
        }

        currentRecord.DateModified = new Date();
        currentRecord.LastUpdatedByID = ManageSQLDatabase.AuthorID;
        currentRecord.LastUpdatedBy = ManageSQLDatabase.AuthorName;

        owerDb.upsertKnowbase(currentRecord);

        Intent resultIntent = new Intent();
        setResult(Activity.RESULT_OK, resultIntent);
        finish();
    }
}
