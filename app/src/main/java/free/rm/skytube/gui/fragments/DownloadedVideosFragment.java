package free.rm.skytube.gui.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import free.rm.skytube.R;
import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.businessobjects.FeedFilter;
import free.rm.skytube.businessobjects.VideoCategory;
import free.rm.skytube.businessobjects.YouTube.POJOs.CardData;
import free.rm.skytube.businessobjects.YouTube.newpipe.ContentId;
import free.rm.skytube.businessobjects.db.DownloadedVideosDb;
import free.rm.skytube.businessobjects.interfaces.CardListener;
import free.rm.skytube.databinding.FragmentDownloadsBinding;
import free.rm.skytube.gui.businessobjects.adapters.OrderableVideoGridAdapter;
import free.rm.skytube.gui.businessobjects.fragments.OrderableVideosGridFragment;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;

/**
 * A fragment that holds videos downloaded by the user.
 */
public class DownloadedVideosFragment extends OrderableVideosGridFragment implements CardListener {
    private FragmentDownloadsBinding binding;
    private boolean hasItemsInDb;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, @Nullable Bundle savedInstanceState) {
        initDownloads(container.getContext(), new OrderableVideoGridAdapter(DownloadedVideosDb.getVideoDownloadsDb()), FragmentDownloadsBinding.inflate(inflater, container, false));
        return binding.getRoot();
    }

    private void initDownloads(final Context context, final OrderableVideoGridAdapter videoGridAdapterParam, final FragmentDownloadsBinding bindingParam) {
        this.binding = bindingParam;
        videoGridAdapterParam.setVideoGridUpdated((hasItems, videosFilteredOut) ->
                setupUiAccordingToVideos(hasItems, videosFilteredOut));
        initOrderableVideos(context, videoGridAdapterParam, bindingParam.videosGridview);
        setupFilterEmptyViewButtons(binding.filterEmptyView);
        DownloadedVideosDb.getVideoDownloadsDb().registerListener(this);
        setupUiAccordingToVideos(false, false);

        populateList();
    }

    @Override
    public void onDestroyView() {
        DownloadedVideosDb.getVideoDownloadsDb().unregisterListener(this);
        binding = null;
        super.onDestroyView();
    }

	@Override
	protected VideoCategory getVideoCategory() {
		return VideoCategory.DOWNLOADED_VIDEOS;
	}


	@Override
	public String getFragmentName() {
		return SkyTubeApp.getStr(R.string.downloads);
	}

	@Override
	public int getPriority() {
		return 4;
	}

	@Override
	public String getBundleKey() {
		return MainFragment.DOWNLOADED_VIDEOS_FRAGMENT;
	}

    @Override
    public void onCardAdded(final CardData card) {
        videoGridAdapter.onCardAdded(card);
        hasItemsInDb = true;
        setupUiAccordingToVideos(true, false);
    }

    @Override
    public void onCardDeleted(final ContentId card) {
        videoGridAdapter.onCardDeleted(card);
        populateList();
    }

    private void populateList() {
        DownloadedVideosDb.getVideoDownloadsDb().getTotalCount()
                .observeOn(AndroidSchedulers.mainThread())
                .doOnSuccess(numberOfVideos -> {
                    hasItemsInDb = numberOfVideos > 0;
                    final boolean hasItems = videoGridAdapter != null && videoGridAdapter.getItemCount() > 0;
                    final boolean videosFilteredOut = hasItemsInDb && !hasItems
                            && FeedFilter.getInstance().isActive();
                    setupUiAccordingToVideos(hasItems, videosFilteredOut);
                }).subscribe();
    }

    /**
     * Show either the video grid, the normal empty message, or the filtered-out panel.
     */
    private void setupUiAccordingToVideos(boolean hasItems, boolean videosFilteredOut) {
        if (binding == null || gridviewBinding == null) {
            return;
        }
        setupFilterEmptyUi(binding.filterEmptyView, gridviewBinding.swipeRefreshLayout,
                binding.noDownloadedVideosText, hasItems, videosFilteredOut && hasItemsInDb);
    }

}
