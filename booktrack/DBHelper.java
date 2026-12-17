package com.dmytro.booktrack;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class DBHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "booktrack.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "books";

    private static DBHelper instance;
    public static synchronized DBHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DBHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE books ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 200), "
                + "author TEXT NOT NULL DEFAULT '', "
                + "year INTEGER, "
                + "total_pages INTEGER NOT NULL CHECK (total_pages BETWEEN 1 AND 10000), "
                + "current_page INTEGER NOT NULL DEFAULT 0, "
                + "status INTEGER NOT NULL DEFAULT 0 CHECK (status IN (0, 1, 2)), "
                + "rating INTEGER CHECK (rating IS NULL "
                + "OR (rating BETWEEN 1 AND 5 AND status = 2)), "
                + "created_at INTEGER NOT NULL, "
                + "updated_at INTEGER NOT NULL, "
                + "CHECK ((status = 0 AND current_page = 0) "
                + "OR (status = 1 AND current_page >= 0 AND current_page < total_pages) "
                + "OR (status = 2 AND current_page = total_pages)))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }


    public long addBook(String title, String author, Integer year, int totalPages,
                        StatusForBooks status, int currentPage) {
        long now = System.currentTimeMillis();
        ContentValues values = infoValues(title, author, year, totalPages);
        values.put("status", status.getCode());
        values.put("current_page", pageFor(status, currentPage, totalPages));
        values.put("created_at", now);
        values.put("updated_at", now);
        return getWritableDatabase().insertOrThrow(TABLE, null, values);
    }
    public List<Book> getBooks(StatusForBooks filter) {
        String where = filter == null ? null : "status = ?";
        String[] args = filter == null
                ? null : new String[]{String.valueOf(filter.getCode())};
        List<Book> books = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(TABLE, null, where, args,
                null, null, "updated_at DESC, _id DESC")) {
            while (cursor.moveToNext()) {
                books.add(readBook(cursor));
            }
        }
        return books;
    }
    public Book getBook(long id) {
        try (Cursor cursor = getReadableDatabase().query(TABLE, null, "_id = ?",
                idArgs(id), null, null, null)) {
            return cursor.moveToFirst() ? readBook(cursor) : null;
        }
    }

    public boolean updateBookInfo(long id, String title, String author, Integer year,
                                  int totalPages, boolean markFinished) {
        Book old = getBook(id);
        if (old == null) return false;

        StatusForBooks status = markFinished ? StatusForBooks.FINISHED : old.getStatus();
        ContentValues values = infoValues(title, author, year, totalPages);

        boolean unchanged = status == old.getStatus()
                && old.getTitle().equals(values.getAsString("title"))
                && old.getAuthor().equals(values.getAsString("author"))
                && Objects.equals(old.getYear(), year)
                && old.getTotalPages() == totalPages;
        if (unchanged) return false;

        values.put("status", status.getCode());
        values.put("current_page", pageFor(status, old.getCurrentPage(), totalPages));
        return update(id, values);
    }

    public boolean updateStatus(long id, StatusForBooks status) {
        Book old = getBook(id);
        if (old == null) return false;
        if (old.getStatus() == status) return true;

        ContentValues values = new ContentValues();
        values.put("status", status.getCode());
        values.put("current_page", pageFor(status, 0, old.getTotalPages()));
        values.putNull("rating");
        return update(id, values);
    }

    public boolean updateCurrentPage(long id, int page) {
        Book old = getBook(id);
        if (old == null || old.getStatus() != StatusForBooks.READING) return false;
        if (old.getCurrentPage() == page) return true;

        ContentValues values = new ContentValues();
        values.put("current_page", page);
        return update(id, values);
    }

    public boolean updateRating(long id, Integer rating) {
        Book old = getBook(id);
        if (old == null || old.getStatus() != StatusForBooks.FINISHED) return false;
        if (Objects.equals(old.getRating(), rating)) return true;

        ContentValues values = new ContentValues();
        values.put("rating", rating);
        return update(id, values);
    }

    public boolean deleteBook(long id) {
        return getWritableDatabase().delete(TABLE, "_id = ?", idArgs(id)) > 0;
    }

    private boolean update(long id, ContentValues values) {
        values.put("updated_at", System.currentTimeMillis());
        return getWritableDatabase().update(TABLE, values, "_id = ?", idArgs(id)) > 0;
    }
    private ContentValues infoValues(String title, String author, Integer year,
                                     int totalPages) {
        ContentValues values = new ContentValues();
        values.put("title", title.trim());
        values.put("author", author.trim());
        values.put("year", year);
        values.put("total_pages", totalPages);
        return values;
    }
    private int pageFor(StatusForBooks status, int currentPage, int totalPages) {
        if (status == StatusForBooks.PLANNED) return 0;
        if (status == StatusForBooks.FINISHED) return totalPages;
        return currentPage;
    }
    private String[] idArgs(long id) {
        return new String[]{String.valueOf(id)};
    }
    private Book readBook(Cursor c) {
        int year = c.getColumnIndexOrThrow("year");
        int rating = c.getColumnIndexOrThrow("rating");
        return new Book(
                c.getLong(c.getColumnIndexOrThrow("_id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("author")),
                c.isNull(year) ? null : c.getInt(year),
                c.getInt(c.getColumnIndexOrThrow("total_pages")),
                c.getInt(c.getColumnIndexOrThrow("current_page")),
                StatusForBooks.fromCode(c.getInt(c.getColumnIndexOrThrow("status"))),
                c.isNull(rating) ? null : c.getInt(rating),
                c.getLong(c.getColumnIndexOrThrow("created_at")));
    }
}