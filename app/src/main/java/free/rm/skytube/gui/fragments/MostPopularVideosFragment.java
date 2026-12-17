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

package free.rm.skytube.gui.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.businessobjects.VideoCategory;
import free.rm.skytube.databinding.FragmentTrendingBinding;
import free.rm.skytube.gui.businessobjects.adapters.VideoGridAdapter;

/**
 * A fragment that holds today's most popular videos.
 *
 * <p>The displayed feed is selected in the right-side filter panel (trending, podcasts, gaming,
 * movies &amp; shows or music, optionally restricted to a country).  When the selected source does
 * not return any videos, a permanent panel explains the situation instead of a transient toast.</p>
 */
public class MostPopularVideosFragment extends VideosGridFragment {
	private FragmentTrendingBinding binding;

	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
							 @Nullable Bundle savedInstanceState) {
		initTrending(inflater.getContext(), FragmentTrendingBinding.inflate(inflater, container, false));
		return binding.getRoot();
	}

	private void initTrending(@NonNull Context context, @NonNull FragmentTrendingBinding bindingParam) {
		this.binding = bindingParam;
		final VideoGridAdapter adapter = new VideoGridAdapter();
		// Fetch errors are displayed in the permanent error panel, not as toasts.
		adapter.setErrorToastsEnabled(false);
		adapter.setVideoGridUpdated((hasItems, videosFilteredOut) -> showErrorPanel(!hasItems));
		initVideos(context, adapter, bindingParam.videosGridview);
		showErrorPanel(false);
	}

	/**
	 * Show either the video grid or the permanent panel explaining that the selected trending
	 * source did not return any videos.
	 */
	private void showErrorPanel(boolean show) {
		if (binding == null || gridviewBinding == null) {
			return;
		}
		gridviewBinding.swipeRefreshLayout.setVisibility(show ? View.GONE : View.VISIBLE);
		binding.trendingErrorText.setVisibility(show ? View.VISIBLE : View.GONE);
	}

	@Override
	public void onDestroyView() {
		binding = null;
		super.onDestroyView();
	}

	@Override
	protected VideoCategory getVideoCategory() {
		return VideoCategory.MOST_POPULAR;
	}

	@Override
	boolean hasFilterDrawerPanel() {
		return true;
	}

	@Override
	public String getFragmentName() {
		return SkyTubeApp.getFragmentNames().getName(getBundleKey());
	}

	@Override
	public int getPriority() {
		return 1;
	}

	@Override
	public String getBundleKey() {
		return MainFragment.MOST_POPULAR_VIDEOS_FRAGMENT;
	}
}
