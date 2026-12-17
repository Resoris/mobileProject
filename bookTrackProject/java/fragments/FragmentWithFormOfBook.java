package com.dmytro.booktrack;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import java.util.Calendar;

public class FragmentWithFormOfBook extends Fragment {

    private EditText editTitle, editAuthor, editYear, editPages, editCurrentPage;
    private RadioGroup groupStatus;
    private View saveButton;
    private DBHelper db;
    private long editId = -1;

    public FragmentWithFormOfBook() {
        super(R.layout.fragment_with_form_of_book);
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        db = DBHelper.getInstance(requireContext());

        editTitle = view.findViewById(R.id.edit_title);
        editAuthor = view.findViewById(R.id.edit_author);
        editYear = view.findViewById(R.id.edit_year);
        editPages = view.findViewById(R.id.edit_pages);
        editCurrentPage = view.findViewById(R.id.edit_current_page);
        groupStatus = view.findViewById(R.id.group_status);
        saveButton = view.findViewById(R.id.button_save);
        editAuthor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});

        Bundle args = getArguments();
        if (args != null && args.containsKey("book_id")) {
            editId = args.getLong("book_id");
        }

        if (editId != -1) {
            setupEditMode(savedInstanceState == null);
        } else {
            groupStatus.setOnCheckedChangeListener((group, id) ->
                    editCurrentPage.setVisibility(
                            id == R.id.radio_reading ? View.VISIBLE : View.GONE));
        }

        saveButton.setOnClickListener(v -> save());
        view.findViewById(R.id.button_cancel).setOnClickListener(v ->
                getParentFragmentManager().popBackStack());
    }

    private boolean alive() {
        return isAdded() && getView() != null;
    }

    private void showError(int messageRes) {
        Toast.makeText(requireContext(), messageRes, Toast.LENGTH_SHORT).show();
    }

    private void setupEditMode(boolean prefill) {
        groupStatus.setVisibility(View.GONE);
        editCurrentPage.setVisibility(View.GONE);
        saveButton.setEnabled(false);

        final long id = editId;
        DBExecutor.execute(
                () -> db.getBook(id),
                book -> {
                    if (!alive()) return;
                    if (book == null) {
                        showError(R.string.msg_book_not_found);
                        getParentFragmentManager().popBackStack();
                        return;
                    }
                    if (prefill) {
                        editTitle.setText(book.getTitle());
                        editAuthor.setText(book.getAuthor());
                        if (book.getYear() != null) {
                            editYear.setText(String.valueOf(book.getYear()));
                        }
                        editPages.setText(String.valueOf(book.getTotalPages()));
                    }
                    saveButton.setEnabled(true);
                },
                e -> {
                    if (!alive()) return;
                    showError(R.string.msg_save_failed);
                    getParentFragmentManager().popBackStack();
                });
    }

    private int parseOr(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void save() {
        final String title = editTitle.getText().toString().trim();
        final String author = editAuthor.getText().toString().trim();
        String yearText = editYear.getText().toString().trim();
        String pagesText = editPages.getText().toString();
        String currentText = editCurrentPage.getText().toString();

        if (title.isEmpty() || title.length() > 200) {
            editTitle.setError(getString(R.string.error_title));
            return;
        }

        Integer parsedYear = null;
        if (!yearText.isEmpty()) {
            int y = parseOr(yearText, -1);
            if (y < 1 || y > Calendar.getInstance().get(Calendar.YEAR)) {
                editYear.setError(getString(R.string.error_year));
                return;
            }
            parsedYear = y;
        }
        final Integer year = parsedYear;

        final int pages = parseOr(pagesText, 0);
        if (pages < 1 || pages > 10000) {
            editPages.setError(getString(R.string.error_pages));
            return;
        }

        if (editId != -1) {
            saveEdit(title, author, year, pages);
            return;
        }

        StatusForBooks chosen = StatusForBooks.PLANNED;
        int checked = groupStatus.getCheckedRadioButtonId();
        if (checked == R.id.radio_reading) chosen = StatusForBooks.READING;
        if (checked == R.id.radio_finished) chosen = StatusForBooks.FINISHED;
        final StatusForBooks status = chosen;

        int page = 0;
        if (status == StatusForBooks.READING && !currentText.trim().isEmpty()) {
            page = parseOr(currentText, -1);
            if (page < 0 || page >= pages) {
                editCurrentPage.setError(getString(R.string.error_current_page));
                return;
            }
        }
        final int currentPage = page;

        saveButton.setEnabled(false);
        DBExecutor.execute(
                () -> db.addBook(title, author, year, pages, status, currentPage),
                id -> {
                    if (!alive()) return;
                    Toast.makeText(requireContext(), R.string.book_added,
                            Toast.LENGTH_SHORT).show();
                    getParentFragmentManager().popBackStack();
                },
                e -> {
                    if (!alive()) return;
                    saveButton.setEnabled(true);
                    showError(R.string.msg_save_failed);
                });
    }

    private void saveEdit(String title, String author, Integer year, int pages) {
        saveButton.setEnabled(false);
        final long id = editId;
        DBExecutor.execute(
                () -> db.getBook(id),
                old -> {
                    if (!alive()) return;
                    saveButton.setEnabled(true);
                    if (old == null) {
                        getParentFragmentManager().popBackStack();
                        return;
                    }

                    if (old.getStatus() == StatusForBooks.READING) {
                        if (pages < old.getCurrentPage()) {
                            editPages.setError(getString(R.string.dlg_error_pages_less));
                            return;
                        }
                        if (pages == old.getCurrentPage()) {
                            new AlertDialog.Builder(requireContext())
                                    .setTitle(R.string.dlg_finish_title)
                                    .setMessage(R.string.dlg_finish_message)
                                    .setNegativeButton(R.string.dlg_cancel, null)
                                    .setPositiveButton(R.string.dlg_confirm, (d, w) ->
                                            doUpdate(title, author, year, pages, true))
                                    .show();
                            return;
                        }
                    }

                    doUpdate(title, author, year, pages, false);
                },
                e -> {
                    if (!alive()) return;
                    saveButton.setEnabled(true);
                    showError(R.string.msg_save_failed);
                });
    }

    private void doUpdate(String title, String author, Integer year,
                          int pages, boolean markFinished) {
        saveButton.setEnabled(false);

        final long id = editId;
        DBExecutor.execute(
                () -> db.updateBookInfo(id, title, author, year, pages, markFinished),
                changed -> {
                    if (!alive()) return;
                    if (changed) {
                        Toast.makeText(requireContext(), R.string.msg_changes_saved,
                                Toast.LENGTH_SHORT).show();
                    }
                    getParentFragmentManager().popBackStack();
                },
                e -> {
                    if (!alive()) return;
                    saveButton.setEnabled(true);
                    showError(R.string.msg_save_failed);
                });
    }
}
