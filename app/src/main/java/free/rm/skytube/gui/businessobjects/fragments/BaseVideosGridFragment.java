/*
 * SkyTube
 * Copyright (C) 2017  Ramon Mifsud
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

package free.rm.skytube.gui.businessobjects.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;


import free.rm.skytube.businessobjects.Logger;
import free.rm.skytube.businessobjects.db.PlaybackStatusDb;
import free.rm.skytube.gui.businessobjects.adapters.VideoGridAdapter;
import free.rm.skytube.gui.fragments.VideosGridFragment;

/**
 * A class that supports swipe-to-refresh on {@link VideosGridFragment}.
 */
public abstract class BaseVideosGridFragment extends TabFragment implements SwipeRefreshLayout.OnRefreshListener {
	protected VideoGridAdapter videoGridAdapter;
	private int updateCount = 0;
	private boolean pendingFilterRefresh = false;

	public BaseVideosGridFragment() {
	}

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Logger.w(this, "onCreateView called - call init(...) from the descendant- with videoGridAdapter=%s", videoGridAdapter);
        initBase(container.getContext(), videoGridAdapter);
        return null;
    }

    protected void initBase(@NonNull Context context, VideoGridAdapter videoGridAdapterParam) {
        if (videoGridAdapterParam != null) {
            this.videoGridAdapter = videoGridAdapterParam;
        } else {
            this.videoGridAdapter = new VideoGridAdapter();
        }
        videoGridAdapter.setContext(context);
        if (pendingFilterRefresh) {
            consumePendingFilterRefresh();
        } else if (isFragmentSelected()) {
            videoGridAdapter.initializeList();
        }
    }

	@Override
	public void onRefresh() {
		refreshVideos();
		updateCount = PlaybackStatusDb.getPlaybackStatusDb().getUpdateCounter();
	}

	/**
	 * Reload the videos from the beginning, e.g. after the feed filters have changed.
	 */
	public void refreshVideos() {
		if (videoGridAdapter != null) {
			videoGridAdapter.refresh(true);
		}
	}

	/**
	 * Reload the videos from the beginning, replacing any request which is still in flight.
	 * If the fragment's view is not created yet, remember the refresh and run it as soon as the
	 * adapter is available, so a filter change is never lost.
	 */
	public void refreshVideosWithFilters() {
		pendingFilterRefresh = true;
		consumePendingFilterRefresh();
	}

	/**
	 * Reload the videos from the beginning, replacing any request which is still in flight.
	 * Used when the tab's data source changes (e.g. a different trending kiosk or country).
	 */
	public void reloadVideos() {
		refreshVideosWithFilters();
	}

	private void consumePendingFilterRefresh() {
		if (pendingFilterRefresh && videoGridAdapter != null) {
			pendingFilterRefresh = false;
			videoGridAdapter.refreshWithFilters();
		}
	}

	/**
	 * If the PlaybackStatusDb has been updated (due to clearing or disabling it), refresh the entire VideoGrid.
	 */
	@Override
	public void onResume() {
		super.onResume();
		if (videoGridAdapter != null) {
			videoGridAdapter.initializeList();
		}

		int newUpdateCounter = PlaybackStatusDb.getPlaybackStatusDb().getUpdateCounter();
		if(newUpdateCounter != updateCount) {
			videoGridAdapter.notifyDataSetChanged();
			updateCount = newUpdateCounter;
		}
	}

	@Override
	public void onDestroyView() {
		videoGridAdapter.onDestroy();
		videoGridAdapter = null;
		super.onDestroyView();
	}

	@Override
	public void onDestroy() {
		super.onDestroy();
	}

	@Override
	public void onFragmentSelected() {
		super.onFragmentSelected();
		if (pendingFilterRefresh) {
			consumePendingFilterRefresh();
		} else if (videoGridAdapter != null) {
			videoGridAdapter.initializeList();
		}
	}
}
