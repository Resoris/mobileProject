package com.dmytro.booktrack;

public class Book {
    private final long id;
    private final String title;
    private final String author;
    private final Integer year;
    private final int totalPages;
    private final int currentPage;
    private final StatusForBooks status;
    private final Integer rating;
    private final long createdAt;

    public Book(long id, String title, String author, Integer year, int totalPages,
                int currentPage, StatusForBooks status, Integer rating, long createdAt) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.year = year;
        this.totalPages = totalPages;
        this.currentPage = currentPage;
        this.status = status;
        this.rating = rating;
        this.createdAt = createdAt;
    }

    public long getId() { return id; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public Integer getYear() { return year; }
    public int getTotalPages() { return totalPages; }
    public int getCurrentPage() { return currentPage; }
    public StatusForBooks getStatus() { return status; }
    public Integer getRating() { return rating; }
    public long getCreatedAt() { return createdAt; }

    public int getProgressPercent() {
        int percent = Math.round(currentPage * 100f / totalPages);
        if (currentPage < totalPages && percent > 99) {
            return 99;
        }
        return percent;
    }
}
