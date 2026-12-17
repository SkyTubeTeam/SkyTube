/*
 * SkyTube
 * Copyright (C) 2015  Ramon Mifsud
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
import android.widget.GridView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;

import com.bumptech.glide.Glide;

import free.rm.skytube.R;
import free.rm.skytube.businessobjects.VideoCategory;
import free.rm.skytube.databinding.FilterEmptyViewBinding;
import free.rm.skytube.databinding.VideosGridviewBinding;
import free.rm.skytube.gui.businessobjects.MainActivityListener;
import free.rm.skytube.gui.businessobjects.adapters.VideoGridAdapter;
import free.rm.skytube.gui.businessobjects.fragments.BaseVideosGridFragment;

/**
 * A fragment that will hold a {@link GridView} full of YouTube videos.
 */
public abstract class VideosGridFragment extends BaseVideosGridFragment {
    protected VideosGridviewBinding gridviewBinding;

    public VideosGridFragment() {
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // inflate the layout for this fragment, and initialize
        initVideos(container.getContext(), videoGridAdapter, VideosGridviewBinding.inflate(inflater, container, false));

        return gridviewBinding.getRoot();
    }

    protected void initVideos(@NonNull Context context, VideoGridAdapter videoGridAdapterParam, @NonNull VideosGridviewBinding gridviewBindingParam) {
        initBase(context, videoGridAdapterParam);
        this.gridviewBinding = gridviewBindingParam;
        // setup the video grid view
        videoGridAdapter.setSwipeRefreshLayout(gridviewBindingParam.swipeRefreshLayout);

        VideoCategory category = getVideoCategory();
        if (category != null) {
            videoGridAdapter.setVideoCategory(category, getSearchString());
        }
        videoGridAdapter.setListener((MainActivityListener)getActivity());

        gridviewBinding.gridView.setHasFixedSize(true);
        gridviewBinding.gridView.setLayoutManager(new GridLayoutManager(getActivity(),
                getResources().getInteger(R.integer.video_grid_num_columns)));
        gridviewBinding.gridView.setAdapter(videoGridAdapter);
        gridviewBinding.swipeRefreshLayout.setOnRefreshListener(this);
    }

    @Override
    public void onDestroyView() {
        gridviewBinding.gridView.setAdapter(null);
        gridviewBinding = null;
        super.onDestroyView();
        Glide.get(requireContext()).clearMemory();
    }

    void scrollToTop() {
        gridviewBinding.gridView.smoothScrollToPosition(0);
    }

    boolean isFeedFilteringEnabled() {
        return getVideoCategory().isFeedFilteringEnabled();
    }

    /**
     * @return True when this tab has its own panel in the right-side filter drawer (either the
     * feed filters or, for the Trending tab, the data source selector).
     */
    boolean hasFilterDrawerPanel() {
        return isFeedFilteringEnabled();
    }

    /**
     * Wire the buttons of the shared filtered-out panel.
     */
    protected void setupFilterEmptyViewButtons(FilterEmptyViewBinding filterEmptyBinding) {
        filterEmptyBinding.resetFiltersButton.setOnClickListener(v -> {
            if (getParentFragment() instanceof MainFragment) {
                ((MainFragment) getParentFragment()).resetFeedFilters();
            }
        });
        filterEmptyBinding.showFiltersButton.setOnClickListener(v -> {
            if (getParentFragment() instanceof MainFragment) {
                ((MainFragment) getParentFragment()).showFilterDrawer();
            }
        });
    }

    /**
     * Show either the video grid, the tab's normal empty message, or the shared filtered-out panel.
     */
    protected void setupFilterEmptyUi(FilterEmptyViewBinding filterEmptyBinding, View gridView,
                                      View emptyView, boolean hasItems, boolean videosFilteredOut) {
        if (filterEmptyBinding == null || gridView == null || emptyView == null) {
            return;
        }
        if (videosFilteredOut) {
            gridView.setVisibility(View.GONE);
            emptyView.setVisibility(View.GONE);
            filterEmptyBinding.getRoot().setVisibility(View.VISIBLE);
        } else if (hasItems) {
            gridView.setVisibility(View.VISIBLE);
            emptyView.setVisibility(View.GONE);
            filterEmptyBinding.getRoot().setVisibility(View.GONE);
        } else {
            gridView.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
            filterEmptyBinding.getRoot().setVisibility(View.GONE);
        }
    }

    /**
     * @return Returns the category of videos being displayed by this fragment.
     */
    protected abstract VideoCategory getVideoCategory();

    /**
     * @return Returns the search string used when setting the video category.  (Can be used to
     * set the channel ID in case of VideoCategory.CHANNEL_VIDEOS).
     */
    protected String getSearchString() {
        return null;
    }

    /**
     * @return The fragment/tab name/title.
     */
    public abstract String getFragmentName();

    public abstract int getPriority();

    public String getBundleKey() {
        return null;
    }
}
