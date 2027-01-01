package com.example.calendar4.localsql;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

import com.example.calendar4.records.KnowbaseRecord;

/**
 * Менеджер таблицы KNOWBASE (База знаний).
 */
public class KnowbaseSQLManage {

    public static final String TABLE_KNOWBASE = "KNOWBASE";

    private final SQLiteDatabase db;

    public KnowbaseSQLManage(SQLiteDatabase database) {
        db = database;
    }

    public void deleteKnowbase(Integer id) {
        if (id == null) return;
        db.delete("KNOWBASE", "id=?", new String[]{String.valueOf(id)});
    }

    public KnowbaseRecord getKnowbaseById(Integer id) {
        if (id == null) return null;
        Cursor cursor = db.query("KNOWBASE", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        KnowbaseRecord result = null;
        if (cursor.getCount() > 0) {
            cursor.moveToFirst();
            result = cursorToKnowbase(cursor);
        }
        cursor.close();
        return result;
    }

    public void upsertKnowbase(KnowbaseRecord record) {
        ContentValues values = new ContentValues();
        fillKnowbaseValues(values, record);
        if (record.id != null) {
            int rowsAffected = db.update("KNOWBASE", values, "id=?",
                    new String[]{String.valueOf(record.id)});
            if (rowsAffected == 0) db.insert("KNOWBASE", null, values);
        } else {
            db.insert("KNOWBASE", null, values);
        }
    }

    private void fillKnowbaseValues(ContentValues values, KnowbaseRecord record) {
        SQLNullHelper.putText(values, "Title", record.Title);
        SQLNullHelper.putText(values, "Category", record.Category);
        SQLNullHelper.putText(values, "Content", record.Content);
        SQLNullHelper.putText(values, "Comment", record.Comment);
        SQLNullHelper.putText(values, "AuthorID", record.AuthorID);
        SQLNullHelper.putText(values, "AuthorName", record.AuthorName);
        SQLNullHelper.putText(values, "LastUpdatedByID", record.LastUpdatedByID);
        SQLNullHelper.putText(values, "LastUpdatedBy", record.LastUpdatedBy);
        fillKnowbaseDateValues(values, record);
    }

    private void fillKnowbaseDateValues(ContentValues values, KnowbaseRecord record) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        if (record.DateCreated != null) values.put("DateCreated", sdf.format(record.DateCreated));
        if (record.DateModified != null) values.put("DateModified", sdf.format(record.DateModified));
    }

    /** Возвращает все уникальные непустые значения Category из таблицы KNOWBASE. */
    public String[] getUniqueCategories() {
        ArrayList<String> list = new ArrayList<>();
        Cursor cursor = db.query("KNOWBASE", new String[]{"Category"}, null, null, "Category", null, null);
        if (cursor.getCount() > 0) {
            cursor.moveToFirst();
            while (!cursor.isAfterLast()) {
                String cat = getString(cursor, "Category");
                if (cat != null && !cat.trim().isEmpty() && !list.contains(cat)) {
                    list.add(cat);
                }
                cursor.moveToNext();
            }
        }
        cursor.close();
        String[] result = new String[list.size()];
        list.toArray(result);
        return result;
    }

    public KnowbaseRecord[] getKnowbases(String filter) {
        return getKnowbases(filter, null);
    }

    public KnowbaseRecord[] getKnowbases(String filter, String categoryFilter) {
        ArrayList<KnowbaseRecord> list = new ArrayList<>();
        Cursor cursor = queryKnowbases(filter, categoryFilter);
        if (cursor.getCount() > 0) {
            cursor.moveToFirst();
            while (!cursor.isAfterLast()) {
                list.add(cursorToKnowbase(cursor));
                cursor.moveToNext();
            }
        }
        cursor.close();
        KnowbaseRecord[] records = new KnowbaseRecord[list.size()];
        list.toArray(records);
        return records;
    }

    private Cursor queryKnowbases(String filter, String categoryFilter) {
        ArrayList<String> selectionParts = new ArrayList<>();
        ArrayList<String> argsList = new ArrayList<>();

        if (filter != null && filter.length() >= 3) {
            String searchPattern = "%" + filter.toLowerCase() + "%";
            selectionParts.add("(LOWER(Title) LIKE ? OR LOWER(Category) LIKE ? OR "
                    + "LOWER(Content) LIKE ? OR LOWER(Comment) LIKE ?)");
            argsList.add(searchPattern);
            argsList.add(searchPattern);
            argsList.add(searchPattern);
            argsList.add(searchPattern);
        }

        if (categoryFilter != null && !categoryFilter.isEmpty() && !"ВСЕ".equals(categoryFilter)) {
            selectionParts.add("Category = ?");
            argsList.add(categoryFilter);
        }

        String selection = null;
        if (!selectionParts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < selectionParts.size(); i++) {
                if (i > 0) sb.append(" AND ");
                sb.append(selectionParts.get(i));
            }
            selection = sb.toString();
        }

        String[] selectionArgs = argsList.toArray(new String[0]);
        return db.query("KNOWBASE", null, selection, selectionArgs, null, null, "Title, Category");
    }

    private KnowbaseRecord cursorToKnowbase(Cursor cursor) {
        KnowbaseRecord record = new KnowbaseRecord();
        record.id = getInteger(cursor, "id");
        record.Title = getString(cursor, "Title");
        record.Category = getString(cursor, "Category");
        record.Content = getString(cursor, "Content");
        record.Comment = getString(cursor, "Comment");
        record.AuthorID = getString(cursor, "AuthorID");
        record.AuthorName = getString(cursor, "AuthorName");
        record.LastUpdatedByID = getString(cursor, "LastUpdatedByID");
        record.LastUpdatedBy = getString(cursor, "LastUpdatedBy");
        fillDateFields(record, cursor);
        return record;
    }

    private void fillDateFields(KnowbaseRecord record, Cursor cursor) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        int idxCreated = cursor.getColumnIndex("DateCreated");
        if (idxCreated >= 0 && !cursor.isNull(idxCreated)) {
            try { record.DateCreated = sdf.parse(cursor.getString(idxCreated)); } catch (Exception e) {}
        }
        int idxModified = cursor.getColumnIndex("DateModified");
        if (idxModified >= 0 && !cursor.isNull(idxModified)) {
            try { record.DateModified = sdf.parse(cursor.getString(idxModified)); } catch (Exception e) {}
        }
    }

    private String getString(Cursor cursor, String column) {
        int idx = cursor.getColumnIndex(column);
        if (idx < 0 || cursor.isNull(idx)) return null;
        return cursor.getString(idx);
    }

    private Integer getInteger(Cursor cursor, String column) {
        int idx = cursor.getColumnIndex(column);
        if (idx < 0 || cursor.isNull(idx)) return null;
        return cursor.getInt(idx);
    }
}
