package com.dmytro.booktrack;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.tabs.TabLayout;

public class FragmentWithListOfBooks extends Fragment {
    private DBHelper db;
    private View emptyText;
    private int selectedTab = 0;
    private int loadSeq = 0;
    private final BookAdapter adapter = new BookAdapter();

    public FragmentWithListOfBooks() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_with_list_of_books, container, false);

        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt("tab", 0);
        }

        db = DBHelper.getInstance(requireContext());
        emptyText = view.findViewById(R.id.empty_text);

        emptyText.setVisibility(View.GONE);
        RecyclerView list = view.findViewById(R.id.recycler);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        list.addItemDecoration(
                new DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL));

        adapter.setOnBookClickListener(book -> {
            FragmentBookDetail detail = new FragmentBookDetail();
            Bundle args = new Bundle();
            args.putLong("book_id", book.getId());
            detail.setArguments(args);

            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, detail)
                    .addToBackStack(null)
                    .commit();
        });

        TabLayout tabs = view.findViewById(R.id.tabs);

        TabLayout.Tab savedTab = tabs.getTabAt(selectedTab);
        if (savedTab != null) {
            savedTab.select();
        }

        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                loadBooks();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        view.findViewById(R.id.fab_add).setOnClickListener(v ->
                getParentFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new FragmentWithFormOfBook())
                        .addToBackStack(null)
                        .commit());

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadBooks();
    }

    private boolean alive() {
        return isAdded() && getView() != null;
    }

    private StatusForBooks filterFor(int tab) {
        if (tab == 1) return StatusForBooks.PLANNED;
        if (tab == 2) return StatusForBooks.READING;
        if (tab == 3) return StatusForBooks.FINISHED;
        return null;
    }

    private void loadBooks() {
        final StatusForBooks filter = filterFor(selectedTab);
        final int seq = ++loadSeq;

        DBExecutor.execute(
                () -> db.getBooks(filter),
                books -> {
                    if (!alive() || seq != loadSeq) return;
                    adapter.setBooks(books);
                    emptyText.setVisibility(books.isEmpty() ? View.VISIBLE : View.GONE);
                },
                e -> {
                    if (!alive()) return;
                    Toast.makeText(requireContext(),
                            R.string.msg_save_failed, Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", selectedTab);
    }
}
