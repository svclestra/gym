package rs.greencloud.teretana;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class WorkoutStore extends SQLiteOpenHelper {
    static final class Entry {
        final long id;
        final LocalDate date;
        final String exercise;
        final String notes;
        final List<Integer> reps;
        final List<Double> weights;
        final String photo;

        Entry(long id, LocalDate date, String exercise, String notes, List<Integer> reps, List<Double> weights, String photo) {
            this.id = id;
            this.date = date;
            this.exercise = exercise;
            this.notes = notes;
            this.reps = reps;
            this.weights = weights;
            this.photo = photo;
        }
    }

    WorkoutStore(Context context) {
        super(context, "teretana.db", null, 2);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY, day TEXT NOT NULL, " +
            "exercise TEXT NOT NULL, notes TEXT NOT NULL, reps TEXT NOT NULL)");
        db.execSQL("CREATE INDEX entries_day ON entries(day DESC, id DESC)");
        upgradeV2(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) upgradeV2(db);
    }

    private void upgradeV2(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE entries ADD COLUMN weights TEXT NOT NULL DEFAULT '[]'");
        db.execSQL("ALTER TABLE entries ADD COLUMN photo TEXT NOT NULL DEFAULT ''");
        db.execSQL("CREATE TABLE wellness (day TEXT PRIMARY KEY, sleep REAL, weight REAL, water REAL, energy REAL, notes TEXT)");
        db.execSQL("CREATE TABLE meals (id INTEGER PRIMARY KEY, day TEXT NOT NULL, name TEXT NOT NULL, grams REAL NOT NULL, kcal REAL NOT NULL, protein REAL NOT NULL, carbs REAL NOT NULL, fat REAL NOT NULL, meal TEXT NOT NULL)");
        db.execSQL("CREATE INDEX meals_day ON meals(day)");
    }

    ContentValues wellness(LocalDate date) {
        ContentValues v = new ContentValues();
        try (Cursor c = getReadableDatabase().query("wellness",null,"day=?",new String[]{date.toString()},null,null,null)) {
            if (c.moveToFirst()) android.database.DatabaseUtils.cursorRowToContentValues(c,v);
        }
        return v;
    }
    void saveWellness(LocalDate date, ContentValues values) {
        values.put("day",date.toString());
        if(getWritableDatabase().insertWithOnConflict("wellness",null,values,SQLiteDatabase.CONFLICT_REPLACE)==-1) throw new IllegalStateException("Čuvanje nije uspelo.");
    }
    List<ContentValues> wellnessHistory() {
        List<ContentValues> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("wellness",null,null,null,null,null,"day DESC")) {
            while(c.moveToNext()) { ContentValues v=new ContentValues(); android.database.DatabaseUtils.cursorRowToContentValues(c,v); list.add(v); }
        }
        return list;
    }
    List<ContentValues> meals(LocalDate date) {
        List<ContentValues> list = new ArrayList<>();
        try (Cursor c=getReadableDatabase().query("meals",null,"day=?",new String[]{date.toString()},null,null,"id DESC")) {
            while(c.moveToNext()) { ContentValues v=new ContentValues(); android.database.DatabaseUtils.cursorRowToContentValues(c,v); list.add(v); }
        }
        return list;
    }
    void saveMeal(LocalDate date, ContentValues v) {
        v.put("day",date.toString());
        long id = v.containsKey("id") ? v.getAsLong("id") : 0;
        if(id==0) getWritableDatabase().insertOrThrow("meals",null,v);
        else getWritableDatabase().update("meals",v,"id=?",new String[]{Long.toString(id)});
    }
    void deleteMeal(long id) { getWritableDatabase().delete("meals","id=?",new String[]{Long.toString(id)}); }
    void save(Entry entry) {
        ContentValues values = new ContentValues();
        values.put("day", entry.date.toString());
        values.put("exercise", entry.exercise);
        values.put("notes", entry.notes);
        values.put("reps", new JSONArray(entry.reps).toString());
        values.put("weights", new JSONArray(entry.weights).toString());
        values.put("photo", entry.photo);
        SQLiteDatabase db = getWritableDatabase();
        if (entry.id == 0) {
            db.insertOrThrow("entries", null, values);
        } else if (db.update("entries", values, "id = ?", new String[]{Long.toString(entry.id)}) != 1) {
            throw new IllegalStateException("Unos nije pronađen.");
        }
    }

    void delete(long id) {
        getWritableDatabase().delete("entries", "id = ?", new String[]{Long.toString(id)});
    }

    List<String> exercises() {
        List<String> names = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().rawQuery("SELECT DISTINCT exercise FROM entries", null)) {
            while (rows.moveToNext()) names.add(rows.getString(0));
        }
        return names;
    }

    List<Entry> entries(LocalDate date) {
        List<Entry> entries = new ArrayList<>();
        String where = date == null ? null : "day = ?";
        String[] args = date == null ? null : new String[]{date.toString()};
        try (Cursor rows = getReadableDatabase().query("entries",
                new String[]{"id", "day", "exercise", "notes", "reps", "weights", "photo"}, where, args,
                null, null, "day DESC, id DESC")) {
            while (rows.moveToNext()) {
                JSONArray array = new JSONArray(rows.getString(4));
                List<Integer> reps = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) reps.add(array.getInt(i));
                JSONArray weightsJson = new JSONArray(rows.getString(5));
                List<Double> weights = new ArrayList<>();
                for (int i=0;i<reps.size();i++) weights.add(i < weightsJson.length() && !weightsJson.isNull(i) ? weightsJson.getDouble(i) : null);
                entries.add(new Entry(rows.getLong(0), LocalDate.parse(rows.getString(1)),
                    rows.getString(2), rows.getString(3), reps, weights, rows.getString(6)));
            }
        } catch (JSONException error) {
            throw new IllegalStateException("Greška pri čitanju serija.", error);
        }
        return entries;
    }
}
