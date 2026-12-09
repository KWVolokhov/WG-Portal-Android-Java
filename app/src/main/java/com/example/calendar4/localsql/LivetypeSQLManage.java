package com.example.calendar4.localsql;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.localsql.SQLNullHelper;
import com.example.calendar4.records.livetypeRecord;

/**
 * CRUD for the LIVETYPE table (Types of Life Activity reference book).
 * Same organ/state Number fields as HEALTHPLAN (Head...Skin), plus Name, Category,
 * AuthorID/AuthorName (auto-filled from "Р’РµРґСѓС‰РёР№" in CALPARAM) and DateCreated.
 *
 * NOTE: reuses the existing database connection - receives a SQLiteDatabase
 * (from ManageSQLDatabase) in the constructor and does NOT open its own connection.

 */
public class LivetypeSQLManage {

    public static final String TABLE_LIVETYPE = "LIVETYPE";

    private final SQLiteDatabase db;

    public LivetypeSQLManage(SQLiteDatabase db) {
        this.db = db;
    }

    // Fill-in author from "Р’РµРґСѓС‰РёР№" (CALPARAM) when the record has no author
    private void fillAuthorFromParams(livetypeRecord record) {

        if (record == null) return;
        if (record.AuthorID == null || record.AuthorID.isEmpty()) {
            record.AuthorID = ManageSQLDatabase.AuthorID;
            record.AuthorName = ManageSQLDatabase.AuthorName;
        }
    }

    // ---------------------------------------------------------------------
    // CRUD
    // ---------------------------------------------------------------------

    /** Insert or update a livetypeRecord in the LIVETYPE table. */
    public void upsertLivetype(livetypeRecord record) {

        if (record == null) return;
        ContentValues values = new ContentValues();
        if (record.id != null) values.put("id", record.id);
        if (record.id == null && (record.UNID == null || record.UNID.isEmpty())) {
            record.UNID = java.util.UUID.randomUUID().toString();
        }
        SQLNullHelper.putText(values, "UNID", record.UNID);
        SQLNullHelper.putText(values, "Name", record.Name);
        SQLNullHelper.putText(values, "Category", record.Category);
        SQLNullHelper.putText(values, "Icon", record.Icon);
        // Task 40: Form - ID-РїРѕР»Рµ РґР»СЏ Category, С…СЂР°РЅРёС‚СЃСЏ РІ СЃРІРѕРµР№ РєРѕР»РѕРЅРєРµ Form
        SQLNullHelper.putText(values, "Form", record.Form);
        fillAuthorFromParams(record);
        SQLNullHelper.putText(values, "AuthorID", record.AuthorID);
        SQLNullHelper.putText(values, "AuthorName", record.AuthorName);
        if (record.DateCreated == null) record.DateCreated = new Date();
        if (record.DateCreated != null) {
            values.put("DateCreated", fmtDateTime().format(record.DateCreated));
        }
        putInt(values, "Head", record.Head);
        putInt(values, "Eyes", record.Eyes);
        putInt(values, "Ears", record.Ears);
        putInt(values, "Nose", record.Nose);
        putInt(values, "Throat", record.Throat);
        putInt(values, "Teeth", record.Teeth);

        putInt(values, "Stomach", record.Stomach);

        putInt(values, "Intestines", record.Intestines);

        putInt(values, "Liver", record.Liver);
        putInt(values, "Kidneys", record.Kidneys);
        putInt(values, "Heart", record.Heart);
        putInt(values, "Lungs", record.Lungs);
        putInt(values, "Pressure", record.Pressure);
        putInt(values, "Sleep", record.Sleep);

        putInt(values, "Weight", record.Weight);
        putInt(values, "Nervous", record.Nervous);

        putInt(values, "Morality", record.Morality);

        putInt(values, "Skin", record.Skin);

        // Task 41/42: РЅРѕРІС‹Рµ С‡РёСЃР»РѕРІС‹Рµ РїРѕР»СЏ LIVETYPE
        putInt(values, "Steps", record.Steps);
        putDouble(values, "FoodWeight", record.FoodWeight);
        putDouble(values, "DrinkValue", record.DrinkValue);
        putInt(values, "Kallory", record.Kallory);
        putInt(values, "StepCounter", record.StepCounter);

        TrackSQLManage.saveAndTrackDiff(db, TABLE_LIVETYPE, "id", String.valueOf(record.id), values);

        if (record.id == null) {
            Cursor idCursor = db.query(TABLE_LIVETYPE, new String[]{"id"}, "UNID=?", new String[]{record.UNID}, null, null, null);
            if (idCursor.moveToFirst()) {
                record.id = idCursor.getInt(0);
            }
            idCursor.close();
        }
    }

    /** Delete a LIVETYPE record by its id. */
    public void deleteLivetype(Integer id) {
        if (id == null) return;
        db.delete(TABLE_LIVETYPE, "id=?", new String[]{String.valueOf(id)});
    }

    /** Get a single LIVETYPE record by id, or null when absent. */
    public livetypeRecord getLivetypeById(int id) {
        livetypeRecord record = null;
        Cursor cursor = db.query(TABLE_LIVETYPE, null, "id=?", new String[]{String.valueOf(id)}, null, null, null);
        try {
            if (cursor.getCount() > 0) {
                cursor.moveToFirst();
                record = cursorToRecord(cursor);
            }
        } finally {
            cursor.close();
        }
        return record;
    }

    /** Get the first LIVETYPE record with the given UNID/Form (used as default buttons). */
    public livetypeRecord getLivetypeByUnid(String unid) {
        if (unid == null) return null;
        livetypeRecord record = null;
        Cursor cursor = db.query(TABLE_LIVETYPE, null, "UNID=?", new String[]{unid}, null, null, "id ASC");
        try {
            if (cursor.getCount() > 0) {
                cursor.moveToFirst();
                record = cursorToRecord(cursor);
            }
        } finally {
            cursor.close();
        }
        return record;
    }

    /**
     * All LIVETYPE records sorted by Name (A-Z). When the filter is 3+ characters
     * it also filters by Name or Category (LOWER LIKE).
     */
    public livetypeRecord[] getAllLivetype(String filter) {
        ArrayList<livetypeRecord> list = new ArrayList<>();
        String selection = null;
        String[] args = null;
        if (filter != null && filter.trim().length() >= 3) {
            String pattern = "%" + filter.trim().toLowerCase(Locale.getDefault()) + "%";
            selection = "(LOWER(Name) LIKE ? OR LOWER(Category) LIKE ?)";
            args = new String[]{pattern, pattern};
        }
        Cursor cursor = db.query(TABLE_LIVETYPE, null, selection, args, null, null, "Name COLLATE NOCASE");
        try {
            if (cursor.getCount() > 0) {
                cursor.moveToFirst();
                while (!cursor.isAfterLast()) {
                    list.add(cursorToRecord(cursor));
                    cursor.moveToNext();
                }
            }
        } finally {
            cursor.close();
        }
        return list.toArray(new livetypeRecord[0]);
    }

    private livetypeRecord cursorToRecord(Cursor cursor) {
        livetypeRecord record = new livetypeRecord();
        Integer idVal = getInt(cursor, "id");
        if (idVal != null) record.id = idVal;

        record.UNID = getString(cursor, "UNID");
        record.Name = getString(cursor, "Name");
        record.Category = getString(cursor, "Category");
        record.Icon = getString(cursor, "Icon");
        // Task 40: Form С…СЂР°РЅРёС‚СЃСЏ РІ СЃРІРѕРµР№ РєРѕР»РѕРЅРєРµ; РµСЃР»Рё Сѓ СЃС‚Р°СЂС‹С… Р·Р°РїРёСЃРµР№ РµРіРѕ РЅРµС‚,
        // Form РІС‹РІРѕРґРёС‚СЃСЏ РёР· Category (Form - ID-РїРѕР»Рµ РґР»СЏ Category).
        record.Form = getString(cursor, "Form");
        if (record.Form == null || record.Form.isEmpty()) {
            record.Form = livetypeRecord.formForCategory(record.Category);
        }
        record.AuthorID = getString(cursor, "AuthorID");
        record.AuthorName = getString(cursor, "AuthorName");

        String dc = getString(cursor, "DateCreated");
        if (dc != null) {
            try {
                record.DateCreated = fmtDateTime().parse(dc);
            } catch (Exception e) {
                record.DateCreated = null;
            }
        }

        record.Head = getInt(cursor, "Head");
        record.Eyes = getInt(cursor, "Eyes");
        record.Ears = getInt(cursor, "Ears");
        record.Nose = getInt(cursor, "Nose");
        record.Throat = getInt(cursor, "Throat");
        record.Teeth = getInt(cursor, "Teeth");
        record.Stomach = getInt(cursor, "Stomach");
        record.Intestines = getInt(cursor, "Intestines");
        record.Liver = getInt(cursor, "Liver");
        record.Kidneys = getInt(cursor, "Kidneys");
        record.Heart = getInt(cursor, "Heart");
        record.Lungs = getInt(cursor, "Lungs");
        record.Pressure = getInt(cursor, "Pressure");
        record.Sleep = getInt(cursor, "Sleep");
        record.Weight = getInt(cursor, "Weight");
        record.Nervous = getInt(cursor, "Nervous");
        record.Morality = getInt(cursor, "Morality");
        record.Skin = getInt(cursor, "Skin");
        // Task 41/42: РЅРѕРІС‹Рµ С‡РёСЃР»РѕРІС‹Рµ РїРѕР»СЏ LIVETYPE
        record.Steps = getInt(cursor, "Steps");
        record.FoodWeight = getDouble(cursor, "FoodWeight");
        record.DrinkValue = getDouble(cursor, "DrinkValue");
        record.Kallory = getInt(cursor, "Kallory");
        record.StepCounter = getInt(cursor, "StepCounter");
        return record;
    }

    private String getString(Cursor cursor, String column) {
        int idx = cursor.getColumnIndex(column);
        if (idx >= 0 && !cursor.isNull(idx)) return cursor.getString(idx);
        return null;
    }

    private Integer getInt(Cursor cursor, String column) {
        int idx = cursor.getColumnIndex(column);
        if (idx >= 0 && !cursor.isNull(idx)) return cursor.getInt(idx);
        return null;
    }

    private void putInt(ContentValues values, String column, Integer value) {
        values.put(column, value != null ? value : 0);
    }

    // Task 149: FoodWeight/DrinkValue С…СЂР°РЅСЏС‚СЃСЏ СЃ РґСЂРѕР±РЅРѕР№ С‡Р°СЃС‚СЊСЋ (REAL РІ SQLite).
    private Double getDouble(Cursor cursor, String column) {
        int idx = cursor.getColumnIndex(column);
        if (idx >= 0 && !cursor.isNull(idx)) return cursor.getDouble(idx);
        return null;
    }

    private void putDouble(ContentValues values, String column, Double value) {
        values.put(column, value != null ? value : 0.0);
    }

    private SimpleDateFormat fmtDateTime() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    }
}
