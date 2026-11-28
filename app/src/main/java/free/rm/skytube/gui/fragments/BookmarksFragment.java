/*
 * SkyTube
 * Copyright (C) 2016  Ramon Mifsud
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation (version 3 of the License).
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package free.rm.skytube.gui.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import free.rm.skytube.R;
import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.businessobjects.FeedFilter;
import free.rm.skytube.businessobjects.VideoCategory;
import free.rm.skytube.businessobjects.YouTube.POJOs.CardData;
import free.rm.skytube.businessobjects.YouTube.newpipe.ContentId;
import free.rm.skytube.businessobjects.db.BookmarksDb;
import free.rm.skytube.businessobjects.interfaces.CardListener;
import free.rm.skytube.databinding.FragmentBookmarksBinding;
import free.rm.skytube.gui.businessobjects.adapters.OrderableVideoGridAdapter;
import free.rm.skytube.gui.businessobjects.fragments.OrderableVideosGridFragment;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;

/**
 * Fragment that displays bookmarked videos.
 */
public class BookmarksFragment extends OrderableVideosGridFragment implements CardListener {
    private FragmentBookmarksBinding binding;
    private boolean hasItemsInDb;

    public BookmarksFragment() {
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, @Nullable Bundle savedInstanceState) {
        initBookmarks(container.getContext(), new OrderableVideoGridAdapter(BookmarksDb.getBookmarksDb()), FragmentBookmarksBinding.inflate(inflater, container, false));
        return binding.getRoot();
    }

    private void initBookmarks(@NonNull Context context, @NonNull OrderableVideoGridAdapter videoGridAdapterParam, @NonNull FragmentBookmarksBinding bindingParam) {
        this.binding = bindingParam;
        videoGridAdapterParam.setVideoGridUpdated((hasItems, videosFilteredOut) ->
                setupUiAccordingToVideos(hasItems, videosFilteredOut));
        initOrderableVideos(context, videoGridAdapterParam, bindingParam.videosGridview);
        setupFilterEmptyViewButtons(binding.filterEmptyView);
        BookmarksDb.getBookmarksDb().registerListener(this);
        setupUiAccordingToVideos(false, false);

        populateList();
    }

    private void populateList() {
        BookmarksDb.getBookmarksDb().getTotalBookmarkCount()
                .observeOn(AndroidSchedulers.mainThread())
                .doOnSuccess(numberOfBookmarks -> {
                    hasItemsInDb = numberOfBookmarks > 0;
                    final boolean hasItems = videoGridAdapter != null && videoGridAdapter.getItemCount() > 0;
                    final boolean videosFilteredOut = hasItemsInDb && !hasItems
                            && FeedFilter.getInstance().isActive();
                    setupUiAccordingToVideos(hasItems, videosFilteredOut);
                }).subscribe();
    }

    @Override
    public void onCardAdded(final CardData card) {
        videoGridAdapter.onCardAdded(card);
        hasItemsInDb = true;
        setupUiAccordingToVideos(true, false);
    }

    @Override
    public void onCardDeleted(final ContentId contentId) {
        videoGridAdapter.onCardDeleted(contentId);
        populateList();
    }

	@Override
	protected VideoCategory getVideoCategory() {
		return VideoCategory.BOOKMARKS_VIDEOS;
	}
	

	@Override
	public String getFragmentName() {
		return SkyTubeApp.getStr(R.string.bookmarks);
	}

	@Override
	public int getPriority() {
		return 3;
	}

	@Override
	public String getBundleKey() {
		return MainFragment.BOOKMARKS_FRAGMENT;
	}

    @Override
    public void onDestroyView() {
        BookmarksDb.getBookmarksDb().unregisterListener(this);
        binding = null;
        super.onDestroyView();
    }

    /**
     * Show either the video grid, the normal empty message, or the filtered-out panel.
     */
    private void setupUiAccordingToVideos(boolean hasItems, boolean videosFilteredOut) {
        if (binding == null || gridviewBinding == null) {
            return;
        }
        setupFilterEmptyUi(binding.filterEmptyView, gridviewBinding.swipeRefreshLayout,
                binding.noBookmarkedVideosText, hasItems, videosFilteredOut && hasItemsInDb);
    }

}
