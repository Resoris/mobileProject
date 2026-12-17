package com.dmytro.booktrack;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class BookAdapter extends RecyclerView.Adapter<BookAdapter.BookHolder> {

    public interface OnBookClickListener {
        void onBookClick(Book book);
    }

    private List<Book> books = new ArrayList<>();
    private OnBookClickListener clickListener;

    public void setOnBookClickListener(OnBookClickListener listener) {
        this.clickListener = listener;
    }

    public void setBooks(List<Book> books) {
        this.books = books;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BookHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.book, parent, false);
        return new BookHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BookHolder holder, int position) {
        Book book = books.get(position);
        holder.title.setText(book.getTitle());

        if (book.getAuthor().isEmpty()) {
            holder.author.setText(R.string.unknown_author);
        } else {
            holder.author.setText(book.getAuthor());
        }

        holder.progress.setProgress(book.getProgressPercent());
        holder.percent.setText(book.getProgressPercent() + "%");

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onBookClick(book);
            }
        });
    }

    @Override
    public int getItemCount() {
        return books.size();
    }

    static class BookHolder extends RecyclerView.ViewHolder {
        TextView title, author, percent;
        ProgressBar progress;

        BookHolder(View view) {
            super(view);
            title = view.findViewById(R.id.item_title);
            author = view.findViewById(R.id.item_author);
            progress = view.findViewById(R.id.item_progress);
            percent = view.findViewById(R.id.item_percent);
        }
    }
}
