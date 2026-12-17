package com.dmytro.booktrack;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.Callable;

public class FragmentBookDetail extends Fragment {
    private DBHelper db;
    private Book book;
    private long bookId;
    private boolean busy = false;
    private boolean deleted = false;

    private TextView title, author, year, pages;
    private TextView percent, addedDate;

    private ProgressBar progress;
    private EditText currentPage;
    private RatingBar rating;
    private RadioGroup statusGroup;

    private View readingControls, ratingControls;

    private final RadioGroup.OnCheckedChangeListener statusListener =
            (group, checkedId) -> onStatusPicked(statusFromId(checkedId));

    public FragmentBookDetail() {
    }

    @Override
    public View onCreateView(
            LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_book_detail,
                container,
                false
        );

        db = DBHelper.getInstance(requireContext());
        bookId = requireArguments().getLong("book_id");
        title = view.findViewById(R.id.detail_title);
        author = view.findViewById(R.id.detail_author);
        year = view.findViewById(R.id.detail_year);
        pages = view.findViewById(R.id.detail_pages);
        statusGroup = view.findViewById(R.id.detail_status_group);
        percent = view.findViewById(R.id.detail_percent);
        addedDate = view.findViewById(R.id.detail_added_date);
        progress = view.findViewById(R.id.detail_progress);
        currentPage = view.findViewById(R.id.detail_current_page);
        rating = view.findViewById(R.id.detail_rating);
        readingControls = view.findViewById(R.id.reading_controls);
        ratingControls = view.findViewById(R.id.rating_controls);
        Button savePage = view.findViewById(R.id.button_save_page);
        Button edit = view.findViewById(R.id.button_edit);
        Button delete = view.findViewById(R.id.button_delete);

        savePage.setOnClickListener(v -> saveCurrentPage());
        delete.setOnClickListener(v -> confirmDelete());

        edit.setOnClickListener(v -> {
            FragmentWithFormOfBook form = new FragmentWithFormOfBook();
            Bundle args = new Bundle();
            args.putLong("book_id", bookId);
            form.setArguments(args);

            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, form)
                    .addToBackStack(null)
                    .commit();
        });

        statusGroup.setOnCheckedChangeListener(statusListener);

        rating.setOnRatingBarChangeListener((bar, value, fromUser) -> {
            if (!fromUser || book == null) return;
            final Integer newRating = value < 1 ? null : (int) value;
            runUpdate(() -> db.updateRating(bookId, newRating), 0);
        });
        return view;
    }
    @Override
    public void onResume() {
        super.onResume();
        loadBook();
    }
    private boolean alive() {
        return isAdded() && getView() != null;
    }
    private void toast(int messageRes) {
        Toast.makeText(requireContext(), messageRes, Toast.LENGTH_SHORT).show();
    }
    private void loadBook() {
        DBExecutor.execute(
                () -> db.getBook(bookId),
                loaded -> {
                    if (!alive() || deleted) return;
                    if (loaded == null) {
                        toast(R.string.msg_book_not_found);
                        getParentFragmentManager().popBackStack();
                        return;
                    }
                    book = loaded;
                    showBook();
                },
                e -> {
                    if (!alive() || deleted) return;
                    toast(R.string.msg_save_failed);
                });
    }
    private void runUpdate(Callable<Boolean> write, int successMessageRes) {
        if (busy) {
            if (book != null) showBook();
            return;
        }
        busy = true;
        DBExecutor.execute(
                () -> {
                    write.call();
                    return db.getBook(bookId);
                },
                loaded -> {
                    busy = false;
                    if (!alive() || deleted) return;
                    if (loaded == null) {
                        toast(R.string.msg_book_not_found);
                        getParentFragmentManager().popBackStack();
                        return;
                    }
                    book = loaded;
                    showBook();
                    if (successMessageRes != 0) toast(successMessageRes);
                },
                e -> {
                    busy = false;
                    if (!alive() || deleted) return;
                    toast(R.string.msg_save_failed);
                    if (book != null) showBook();
                });
    }
    private void showBook() {
        title.setText(book.getTitle());

        String bookAuthor = book.getAuthor();
        if (bookAuthor == null || bookAuthor.isEmpty()) {
            author.setText(R.string.unknown_author);
        } else {
            author.setText(bookAuthor);
        }

        if (book.getYear() != null && book.getYear() > 0) {
            year.setText(getString(R.string.detail_year_fmt, book.getYear()));
            year.setVisibility(View.VISIBLE);
        } else {
            year.setVisibility(View.GONE);
        }

        pages.setText(getString(R.string.detail_pages_fmt, book.getTotalPages()));
        setStatusChecked(book.getStatus());
        int progressValue = book.getProgressPercent();
        progress.setProgress(progressValue);
        percent.setText(getString(R.string.detail_progress_fmt, progressValue));

        if (book.getStatus() == StatusForBooks.READING) {
            readingControls.setVisibility(View.VISIBLE);
            currentPage.setText(String.valueOf(book.getCurrentPage()));
        } else {
            readingControls.setVisibility(View.GONE);
        }

        if (book.getStatus() == StatusForBooks.FINISHED) {
            ratingControls.setVisibility(View.VISIBLE);
            rating.setRating(book.getRating() == null ? 0 : book.getRating());
        } else {
            ratingControls.setVisibility(View.GONE);
        }

        SimpleDateFormat format =
                new SimpleDateFormat("dd.MM.yyyy");
        addedDate.setText(getString(R.string.detail_added_fmt,
                format.format(new Date(book.getCreatedAt()))));
    }
    private int idFor(StatusForBooks s) {
        if (s == StatusForBooks.READING) return R.id.status_reading;
        if (s == StatusForBooks.FINISHED) return R.id.status_finished;
        return R.id.status_planned;
    }
    private StatusForBooks statusFromId(int id) {
        if (id == R.id.status_planned) return StatusForBooks.PLANNED;
        if (id == R.id.status_reading) return StatusForBooks.READING;
        if (id == R.id.status_finished) return StatusForBooks.FINISHED;
        return null;
    }
    private void setStatusChecked(StatusForBooks s) {
        statusGroup.setOnCheckedChangeListener(null);
        statusGroup.check(idFor(s));
        statusGroup.setOnCheckedChangeListener(statusListener);
    }
    private void onStatusPicked(StatusForBooks target) {
        if (book == null || target == null) return;
        StatusForBooks from = book.getStatus();
        if (target == from) return;

        if (busy) {
            setStatusChecked(from);
            return;
        }
        boolean hasProgress = book.getCurrentPage() > 0;
        int titleRes = 0, messageRes = 0;

        if (from == StatusForBooks.READING && target == StatusForBooks.PLANNED && hasProgress) {
            titleRes = R.string.dlg_to_planned_title;
            messageRes = R.string.dlg_to_planned_message;
        } else if (from == StatusForBooks.READING && target == StatusForBooks.FINISHED && hasProgress) {
            titleRes = R.string.dlg_finish_title;
            messageRes = R.string.dlg_finish_message;
        } else if (from == StatusForBooks.FINISHED) {
            titleRes = R.string.dlg_reset_title;
            messageRes = R.string.dlg_reset_message;
        }
        if (titleRes == 0) {
            applyStatus(target);
            return;
        }
        setStatusChecked(from);

        new AlertDialog.Builder(requireContext())
                .setTitle(titleRes)
                .setMessage(messageRes)
                .setNegativeButton(R.string.dlg_cancel, null)
                .setPositiveButton(R.string.dlg_confirm, (d, w) -> applyStatus(target))
                .show();
    }
    private void applyStatus(StatusForBooks target) {
        runUpdate(() -> db.updateStatus(bookId, target), 0);
    }
    private void saveCurrentPage() {
        if (book == null) return;

        String value = currentPage.getText().toString().trim();

        if (TextUtils.isEmpty(value)) {
            currentPage.setError(getString(R.string.detail_error_page_empty));
            return;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            currentPage.setError(getString(R.string.detail_error_page_invalid));
            return;
        }
        final int page = parsed;

        if (page < 0 || page > book.getTotalPages()) {
            currentPage.setError(getString(R.string.detail_error_page_range,
                    book.getTotalPages()));
            return;
        }
        if (page == book.getTotalPages()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.dlg_finish_title)
                    .setMessage(R.string.dlg_finish_message)
                    .setNegativeButton(R.string.dlg_cancel, null)
                    .setPositiveButton(R.string.dlg_confirm, (d, w) ->
                            applyStatus(StatusForBooks.FINISHED))
                    .show();
            return;
        }
        int message = page == book.getCurrentPage() ? 0 : R.string.msg_progress_saved;
        runUpdate(() -> db.updateCurrentPage(bookId, page), message);
    }
    private void confirmDelete() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dlg_delete_title)
                .setMessage(R.string.dlg_delete_message)
                .setNegativeButton(R.string.dlg_cancel, null)
                .setPositiveButton(R.string.dlg_delete_confirm, (dialog, which) -> deleteBook())
                .show();
    }
    private void deleteBook() {
        if (busy) return;
        busy = true;
        DBExecutor.execute(
                () -> db.deleteBook(bookId),
                ok -> {
                    busy = false;
                    deleted = true;
                    if (!alive()) return;
                    toast(R.string.msg_book_deleted);
                    getParentFragmentManager().popBackStack();
                },
                e -> {
                    busy = false;
                    if (!alive()) return;
                    toast(R.string.msg_save_failed);
                });
    }
}
