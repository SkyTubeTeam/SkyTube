package free.rm.skytube.gui.fragments;

import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentPagerAdapter;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.tabs.TabLayout;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import free.rm.skytube.R;
import free.rm.skytube.app.EventBus;
import free.rm.skytube.app.FeedUpdateTask;
import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.app.utils.WeaklyReferencedMap;
import free.rm.skytube.businessobjects.FeedFilter;
import free.rm.skytube.businessobjects.Logger;
import free.rm.skytube.businessobjects.TrendingSource;
import free.rm.skytube.businessobjects.YouTube.newpipe.ChannelId;
import free.rm.skytube.businessobjects.YouTube.newpipe.NewPipeService;
import free.rm.skytube.databinding.FilterDrawerBinding;
import free.rm.skytube.databinding.FragmentMainBinding;
import free.rm.skytube.databinding.SubsDrawerBinding;
import free.rm.skytube.gui.activities.BaseActivity;
import free.rm.skytube.gui.businessobjects.adapters.SubsAdapter;
import free.rm.skytube.gui.businessobjects.fragments.FragmentEx;

public class MainFragment extends FragmentEx {
	// Constants for saving the state of this Fragment's child Fragments
	public static final String MOST_POPULAR_VIDEOS_FRAGMENT = "MainFragment.mostPopularVideosFragment";
	public static final String SUBSCRIPTIONS_FEED_FRAGMENT = "MainFragment.subscriptionsFeedFragment";
	public static final String BOOKMARKS_FRAGMENT = "MainFragment.bookmarksFragment";
	public static final String DOWNLOADED_VIDEOS_FRAGMENT = "MainFragment.downloadedVideosFragment";
	public static final String SHOULD_SELECTED_FEED_TAB = "MainFragment.SHOULD_SELECTED_FEED_TAB";

	private static final int TOP_LIST_INDEX = 0;
	private static final long FILTER_DEBOUNCE_MS = 500;

	private FragmentMainBinding fragmentBinding;
	private SubsDrawerBinding subsDrawerBinding;
	private FilterDrawerBinding filterDrawerBinding;
	private DrawerLayout.DrawerListener filterDrawerListener;
	private Runnable filterApplyRunnable;
	private final TextWatcher filterTextWatcher = new TextWatcher() {
		@Override
		public void beforeTextChanged(CharSequence s, int start, int count, int after) {
		}

		@Override
		public void onTextChanged(CharSequence s, int start, int before, int count) {
		}

		@Override
		public void afterTextChanged(Editable s) {
			filterDrawerBinding.filterClearTitleButton.setVisibility(
					s.length() > 0 ? View.VISIBLE : View.GONE);
			scheduleFilterApply();
		}
	};
	private boolean syncingFilterUi = false;

	private Long selectedBeforeTimestamp = null;
	private int[] filterDurationValues = new int[0];

	private SubsAdapter subsAdapter = null;
	private ActionBarDrawerToggle subsDrawerToggle;

	private SimplePagerAdapter videosPagerAdapter = null;

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
							 @Nullable Bundle savedInstanceState) {
		fragmentBinding = FragmentMainBinding.inflate(inflater, container, false);
		subsDrawerBinding = fragmentBinding.subsDrawer;

		// For the non-oss version, when using a Chromecast, returning to this fragment from another fragment that uses
		// CoordinatorLayout results in the SlidingUpPanel to be positioned improperly. We need to redraw the panel
		// to fix this. The oss version just has a no-op method.
		((BaseActivity) getActivity()).redrawPanel();

		// setup the toolbar / actionbar
		setSupportActionBar(fragmentBinding.toolbar);
		getSupportActionBar().setDisplayHomeAsUpEnabled(false);

		// indicate that this fragment has an action bar menu
		setHasOptionsMenu(true);

		subsDrawerToggle = new ActionBarDrawerToggle(
				getActivity(),
				fragmentBinding.subsDrawerLayout,
				R.string.app_name,
				R.string.app_name
		);
		subsDrawerToggle.setDrawerIndicatorEnabled(true);
		final ActionBar actionBar = getSupportActionBar();
		if (actionBar != null) {
			actionBar.setDisplayHomeAsUpEnabled(true);
			actionBar.setHomeButtonEnabled(true);
		}

		SearchView subSearchView = subsDrawerBinding.subsSearchView;
		AutoCompleteTextView autoCompleteTextView = subSearchView
				.findViewById(androidx.appcompat.R.id.search_src_text);
		int fontColor = ContextCompat.getColor(requireContext(), R.color.subs_text);
		autoCompleteTextView.setTextColor(fontColor);
		autoCompleteTextView.setHintTextColor(fontColor);
		final ImageView searchIcon = subsDrawerBinding.subsSearchView
				.findViewById(androidx.appcompat.R.id.search_mag_icon);
		searchIcon.setColorFilter(fontColor);

		if (subsAdapter == null) {
			subsAdapter = new SubsAdapter(getActivity(), subsDrawerBinding.subsDrawerProgressBar);
		}

		subsDrawerBinding.subsDrawerRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
		subsDrawerBinding.subsDrawerRecyclerView.setAdapter(subsAdapter);

		subsDrawerBinding.subsSearchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
			@Override
			public boolean onQueryTextSubmit(String s) {
				return true;
			}

			@Override
			public boolean onQueryTextChange(String s) {
				subsAdapter.filterSubSearch(s);
				return true;
			}
		});

		subsDrawerBinding.subsSearchView.setOnCloseListener(new SearchView.OnCloseListener() {
			@Override
			public boolean onClose() {
				Logger.i(this, "closed search");

				return false;
			}
		});

		filterDrawerBinding = fragmentBinding.filterDrawer;
		setupFilterDrawer();

		videosPagerAdapter = new SimplePagerAdapter(getChildFragmentManager());

		final int tabCount = videosPagerAdapter.getCount();
		fragmentBinding.pager.setOffscreenPageLimit(tabCount > 3 ? tabCount - 1 : tabCount);
		fragmentBinding.pager.setAdapter(videosPagerAdapter);

		fragmentBinding.tabLayout.setupWithViewPager(fragmentBinding.pager);

		fragmentBinding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
			@Override
			public void onTabSelected(TabLayout.Tab tab) {
				fragmentBinding.pager.setCurrentItem(tab.getPosition());
				updateFilterDrawerContent();
				if (!isFilterDrawerAvailable()) {
					closeFilterDrawer();
				}
				requireActivity().invalidateOptionsMenu();
			}

			@Override
			public void onTabUnselected(TabLayout.Tab tab) {
			}

			@Override
			public void onTabReselected(TabLayout.Tab tab) {
				//When current tab reselected scroll to the top of the video list
				VideosGridFragment fragment = videosPagerAdapter.getFragmentFrom(tab, true);
				if (fragment != null && fragment.gridviewBinding != null) {
					fragment.gridviewBinding.gridView.smoothScrollToPosition(TOP_LIST_INDEX);
				} else {
					Logger.i(MainFragment.this, "onTabReselected: %s - %s failed fragment is %s", tab.getPosition(), tab.getText(), fragment);
				}
			}
		});

		// select the default tab:  the default tab is defined by the user through the Preferences
		SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(getActivity());

		// If the app is being opened via the Notification that new videos from Subscribed channels have been found, select the Subscriptions Feed Fragment
		Bundle args = getArguments();
		if (args != null && args.getBoolean(SHOULD_SELECTED_FEED_TAB, false)) {
			fragmentBinding.pager.setCurrentItem(videosPagerAdapter.getIndexOf(SUBSCRIPTIONS_FEED_FRAGMENT));
		} else {
			String defaultTab = sp.getString(getString(R.string.pref_key_default_tab_name), null);
			String[] tabListValues = getTabListValues();

			if (defaultTab == null) {
				int defaultTabNum = Integer.parseInt(sp.getString(getString(R.string.pref_key_default_tab), "0"));
				defaultTab = tabListValues[defaultTabNum];
				sp.edit().putString(getString(R.string.pref_key_default_tab_name), defaultTab).apply();
			}

			// Create a list of non-hidden fragments in order to default to the proper tab
			Set<String> hiddenFragments = SkyTubeApp.getSettings().getHiddenTabs();
			List<String> shownFragmentList = new ArrayList<>();
			for (final String tabListValue : tabListValues) {
				if (!hiddenFragments.contains(tabListValue))
					shownFragmentList.add(tabListValue);
			}
			fragmentBinding.pager.setCurrentItem(shownFragmentList.indexOf(defaultTab));
		}

		// Set the current viewpager fragment as selected, as when the Activity is recreated, the Fragment
		// won't know that it's selected. When the Feeds fragment is the default tab, this will prevent the
		// refresh dialog from showing when an automatic refresh happens.
		videosPagerAdapter.selectTabAtPosition(fragmentBinding.pager.getCurrentItem());
		updateFilterDrawerContent();

		EventBus.getInstance().registerMainFragment(this);

		return fragmentBinding.getRoot();
	}

	private static String[] getTabListValues() {
		return SkyTubeApp.getStringArray(R.array.tab_list_values);
	}

	@Override
	public void onDestroyView() {
		videosPagerAdapter = null;
		subsDrawerBinding.subsDrawerRecyclerView.setAdapter(null); // cleanup the reference from the SubsAdapter back to the view
		subsDrawerToggle = null;
		if (filterDrawerListener != null) {
			fragmentBinding.subsDrawerLayout.removeDrawerListener(filterDrawerListener);
			filterDrawerListener = null;
		}
		if (filterApplyRunnable != null && filterDrawerBinding != null) {
			filterDrawerBinding.getRoot().removeCallbacks(filterApplyRunnable);
		}
		filterApplyRunnable = null;
		filterDrawerBinding = null;
		fragmentBinding = null;
		subsDrawerBinding = null;
		super.onDestroyView();
	}

	@Override
	public void onDestroy() {
		// this should happen after onSaveInstanceState
		super.onDestroy();
	}

	@Override
	public void onActivityCreated(Bundle savedInstanceState) {
		super.onActivityCreated(savedInstanceState);

		subsDrawerToggle.syncState();
	}


	@Override
	public void onResume() {
		super.onResume();

		// when the MainFragment is resumed (e.g. after Preferences is minimized), inform the
		// current fragment that it is selected.
		if (videosPagerAdapter != null && fragmentBinding != null) {
			Logger.d(this, "MAINFRAGMENT RESUMED " + fragmentBinding.tabLayout.getSelectedTabPosition());
			videosPagerAdapter.selectTabAtPosition(fragmentBinding.tabLayout.getSelectedTabPosition());
		}
		// If the selectedFragment is not the subscriptionsFeedFragment, try out refreshing the subs in the background
		if (SkyTubeApp.getSettings().isFullRefreshTimely()) {
			FeedUpdateTask.getInstance().start(this.getContext());
		}
	}

	@Override
	public void onPause() {
		super.onPause();
//		subsAdapter.setContext(null);
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		// Pass the event to ActionBarDrawerToggle, if it returns true, then it has handled the app
		// icon touch event
		if (subsDrawerToggle.onOptionsItemSelected(item)) {
			return true;
		}

		// Handle your other action bar items...
		return super.onOptionsItemSelected(item);
	}

	public void refreshTabs(EventBus.SettingChange settingChange) {
		Logger.i(this, "refreshTabs called");
		switch (settingChange) {
			case HIDE_TABS: {
				videosPagerAdapter.updateVisibleTabs(fragmentBinding.tabLayout);
				break;
			}
			case CONTENT_COUNTRY: {
				videosPagerAdapter.notifyDataSetChanged();
				// Reload the Trending tab so the new country takes effect.
				reloadTrendingVideos();
				break;
			}
			case SUBSCRIPTION_LIST_CHANGED: {
				subsAdapter.refreshSubsList();
				break;
			}
			default:
				break;
		}
	}

	public void notifyChangeChannelNewVideosStatus(ChannelId channelId, boolean newVideos) {
		subsAdapter.changeChannelNewVideosStatus(channelId, newVideos);
	}

	public void notifyChannelRemoved(ChannelId channelId) {
		subsAdapter.removeChannel(channelId);
	}

	public class SimplePagerAdapter extends FragmentPagerAdapter {
		private final WeaklyReferencedMap<String, VideosGridFragment> instantiatedFragments = new WeaklyReferencedMap<>();
		private final List<String> visibleTabs = new ArrayList<>();
		private VideosGridFragment primaryItem;

		public SimplePagerAdapter(FragmentManager fm) {
			// TODO: Investigate, if we need this
			super(fm, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
			setupVisibleTabs();
		}

		synchronized void setupVisibleTabs() {
			visibleTabs.clear();
			Set<String> hiddenTabs = SkyTubeApp.getSettings().getHiddenTabs();
			for (String key : getTabListValues()) {
				if (hiddenTabs.contains(key)) {
					instantiatedFragments.remove(key);
				} else {
					visibleTabs.add(key);
				}
			}
		}

		synchronized void updateVisibleTabs(TabLayout pager) {
			final int currentItem = pager.getSelectedTabPosition();
			String oldSelection = getTabKey(currentItem);
			setupVisibleTabs();
			notifyDataSetChanged();
			if (oldSelection != null && !isVisible(oldSelection)) {
				int newSelection = Math.min(visibleTabs.size() - 1, currentItem);
				if (newSelection>=0) {
					TabLayout.Tab tab = pager.getTabAt(newSelection);
					pager.selectTab(tab);
				}
			}
		}

		@Override
		public void setPrimaryItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
			super.setPrimaryItem(container, position, object);
			if (object != primaryItem) {
				if (primaryItem != null) {
					primaryItem.onFragmentUnselected();
					primaryItem = null;
				}
				if (object instanceof VideosGridFragment) {
					primaryItem = (VideosGridFragment) object;
					primaryItem.onFragmentSelected();
				}
			}

		}

		@Override
		public int getItemPosition(@NonNull Object object) {
			VideosGridFragment fragment = (VideosGridFragment) object;
			String key = fragment.getBundleKey();
			int currPos = visibleTabs.indexOf(key);
			return currPos < 0 ? POSITION_NONE : currPos;
		}

		@Override
		public synchronized Fragment getItem(int position) {
			String key = getTabKey(position);
			if (key != null) {
				return createOrGetFromCache(key, true);
			}
			return null;
		}

		@NonNull
		@Override
		public synchronized Object instantiateItem(@NonNull ViewGroup container, int position) {
			final Object item = super.instantiateItem(container, position);
			// When the activity is recreated, FragmentPagerAdapter restores the fragments which
			// already exist instead of calling getItem(), so they would never make it into the
			// cache.  Register the restored instance as well, otherwise refreshFeedTabs() cannot
			// find (and therefore cannot refresh) the visible feeds after a configuration change
			// or process death.
			if (item instanceof VideosGridFragment) {
				String key = getTabKey(position);
				if (key != null) {
					instantiatedFragments.put(key, (VideosGridFragment) item);
				}
			}
			return item;
		}

		private VideosGridFragment createOrGetFromCache(String key, boolean create) {
			VideosGridFragment fragment = instantiatedFragments.get(key);
			if (fragment == null && create){
				fragment = create(key);
				instantiatedFragments.put(key, fragment);
			}
			return fragment;
		}

		private VideosGridFragment create(String key) {
			// add fragments to list:  do NOT forget to ***UPDATE*** @array/tab_list_values
			if (MOST_POPULAR_VIDEOS_FRAGMENT.equals(key)) {
				return new MostPopularVideosFragment();
			}
			if (SUBSCRIPTIONS_FEED_FRAGMENT.equals(key)) {
				return new SubscriptionsFeedFragment();
			}
			if (BOOKMARKS_FRAGMENT.equals(key)) {
				return new BookmarksFragment();
			}
			if (DOWNLOADED_VIDEOS_FRAGMENT.equals(key)) {
				return new DownloadedVideosFragment();
			}
			return null;
		}

		@Override
		public synchronized int getCount() {
			return visibleTabs.size();
		}

		@Override
		public synchronized void destroyItem(final ViewGroup container, final int position, final Object object) {
			super.destroyItem(container, position, object);
			instantiatedFragments.remove(getTabKey(position));
		}

		private String getTabKey(int position) {
			if (0 <= position && position < visibleTabs.size()) {
				return visibleTabs.get(position);
			}
			return null;
		}

		private int getIndexOf(String fragmentName) {
			return visibleTabs.indexOf(fragmentName);
		}

		private synchronized VideosGridFragment getFragmentFrom(int position, boolean createIfNotFound) {
			String key = getTabKey(position);
			return createOrGetFromCache(key, createIfNotFound);
		}

		private synchronized VideosGridFragment getFragmentFrom(TabLayout.Tab tab, boolean createIfNotFound) {
			return getFragmentFrom(tab.getPosition(), createIfNotFound);
		}

		void refreshFeedTabs() {
			for (String key : visibleTabs) {
				VideosGridFragment fragment = createOrGetFromCache(key, false);
				// Network feeds do not use the filters; reloading them would only reset their
				// pagination and trigger unnecessary network requests.
				if (fragment != null && fragment.isFeedFilteringEnabled()) {
					fragment.refreshVideosWithFilters();
				}
			}
		}

		public synchronized VideosGridFragment selectTabAtPosition(int position) {
			VideosGridFragment fragment = getFragmentFrom(position, true);
			if (fragment != null) {
				fragment.onFragmentSelected();
			}
			return fragment;
		}

		@Override
		public synchronized CharSequence getPageTitle(int position) {
			String tabKey = getTabKey(position);
			if (tabKey != null) {
				return SkyTubeApp.getFragmentNames().getName(tabKey);
			}
			return "Unknown";
		}

		private boolean isVisible(String key) {
			return getIndexOf(key) >= 0;
		}
	}

	@Override
	public void onSaveInstanceState(Bundle outState) {
//		videosPagerAdapter.onSaveInstanceState(outState);

		super.onSaveInstanceState(outState);
	}

	/**
	 * Returns true if either of the drawers is opened.
	 */
	public boolean isDrawerOpen() {
		if (fragmentBinding != null) {
			return fragmentBinding.subsDrawerLayout.isDrawerOpen(GravityCompat.START)
					|| fragmentBinding.subsDrawerLayout.isDrawerOpen(GravityCompat.END);
		} else {
			Logger.e(this, "subsDrawerLayout is null for isDrawerOpen");
			Thread.dumpStack();
			return false;
		}
	}


	/**
	 * Close any opened drawer.
	 */
	public void closeDrawer() {
		if (fragmentBinding != null) {
			fragmentBinding.subsDrawerLayout.closeDrawers();
		} else {
			Logger.e(this, "subsDrawerLayout is null for closeDrawer");
			Thread.dumpStack();
		}
	}

	/**
	 * Open or close the feed filter drawer (which is on the end/right side).
	 */
	public void toggleFilterDrawer() {
		if (fragmentBinding == null || !isFilterDrawerAvailable()) {
			return;
		}
		if (fragmentBinding.subsDrawerLayout.isDrawerOpen(GravityCompat.END)) {
			closeFilterDrawer();
		} else {
			showFilterDrawer();
		}
	}

	/**
	 * @return True when the currently selected tab has a panel in the right-side filter drawer:
	 * either the feed filters (database-backed tabs) or the trending data source selector.
	 */
	public boolean isFilterDrawerAvailable() {
		if (fragmentBinding == null || videosPagerAdapter == null) {
			return false;
		}
		final VideosGridFragment fragment = videosPagerAdapter.getFragmentFrom(
				fragmentBinding.pager.getCurrentItem(), true);
		return fragment != null && fragment.hasFilterDrawerPanel();
	}

	public void showFilterDrawer() {
		if (fragmentBinding != null && isFilterDrawerAvailable()) {
			fragmentBinding.subsDrawerLayout.openDrawer(GravityCompat.END);
		}
	}

	private void closeFilterDrawer() {
		if (fragmentBinding != null) {
			fragmentBinding.subsDrawerLayout.closeDrawer(GravityCompat.END);
		}
	}

	private void setupFilterDrawer() {
		filterApplyRunnable = this::applyFiltersFromUi;
		filterDrawerBinding.filterResetButton.setOnClickListener(v -> resetFeedFilters());
		filterDrawerBinding.filterDateButton.setOnClickListener(v -> showDatePicker());
		filterDrawerBinding.filterClearDateButton.setOnClickListener(v -> {
			selectedBeforeTimestamp = null;
			updateDateButton();
			scheduleFilterApply();
		});
		filterDrawerBinding.filterUnwatchedCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> scheduleFilterApply());
		filterDrawerBinding.filterPartiallyWatchedCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> scheduleFilterApply());
		filterDurationValues = getResources().getIntArray(R.array.filter_duration_values);
		filterDrawerBinding.filterShorterThanSpinner.setOnItemSelectedListener(durationSelectionListener(true));
		filterDrawerBinding.filterLongerThanSpinner.setOnItemSelectedListener(durationSelectionListener(false));
		filterDrawerBinding.filterTitleEdit.addTextChangedListener(filterTextWatcher);
		filterDrawerBinding.filterClearTitleButton.setOnClickListener(v ->
				filterDrawerBinding.filterTitleEdit.setText(""));
		setupTrendingFilterControls();

		filterDrawerListener = new DrawerLayout.DrawerListener() {
			@Override
			public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
			}

			@Override
			public void onDrawerStateChanged(int newState) {
			}

			@Override
			public void onDrawerClosed(@NonNull View drawerView) {
			}

			@Override
			public void onDrawerOpened(@NonNull View drawerView) {
				if (drawerView.getId() == R.id.filter_drawer) {
					syncFilterDrawerFromState();
					syncTrendingFilterFromState();
				}
			}
		};
		fragmentBinding.subsDrawerLayout.addDrawerListener(filterDrawerListener);
		syncFilterDrawerFromState();
		syncTrendingFilterFromState();
	}

	/**
	 * Reflect the currently active filters in the drawer's controls.
	 */
	private void syncFilterDrawerFromState() {
		if (filterDrawerBinding == null) {
			return;
		}
		syncingFilterUi = true;
		try {
			final FeedFilter filter = FeedFilter.getInstance();
            synchronized (filter) {
                selectedBeforeTimestamp = filter.getBeforeTimestamp();
                updateDateButton();
                filterDrawerBinding.filterUnwatchedCheckbox.setChecked(filter.isUnwatchedOnly());
                filterDrawerBinding.filterPartiallyWatchedCheckbox.setChecked(filter.isPartiallyWatchedOnly());
                selectDuration(filterDrawerBinding.filterShorterThanSpinner, filter.getMaxDurationMinutes());
                selectDuration(filterDrawerBinding.filterLongerThanSpinner, filter.getMinDurationMinutes());
                filterDrawerBinding.filterTitleEdit.setText(filter.getTitleQuery());
            }
		} finally {
			syncingFilterUi = false;
		}
	}

	private AdapterView.OnItemSelectedListener durationSelectionListener(boolean maximum) {
		return new AdapterView.OnItemSelectedListener() {
			@Override
			public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
				final Integer selected = durationValue(position);
				final Integer current = maximum
						? FeedFilter.getInstance().getMaxDurationMinutes()
						: FeedFilter.getInstance().getMinDurationMinutes();
				if (!Objects.equals(selected, current)) {
					scheduleFilterApply();
				}
			}

			@Override
			public void onNothingSelected(AdapterView<?> parent) {
			}
		};
	}

	private void selectDuration(Spinner spinner, Integer minutes) {
		final int position = durationPosition(minutes);
		if (spinner.getSelectedItemPosition() != position) {
			spinner.setSelection(position);
		}
	}

	private int durationPosition(Integer minutes) {
		final int value = minutes == null ? 0 : minutes;
		for (int i = 0; i < filterDurationValues.length; i++) {
			if (filterDurationValues[i] == value) {
				return i;
			}
		}
		return 0;
	}

	private Integer durationValue(int position) {
		if (position < 0 || position >= filterDurationValues.length || filterDurationValues[position] == 0) {
			return null;
		}
		return filterDurationValues[position];
	}

	private void updateDateButton() {
		final String label = selectedBeforeTimestamp == null
				? getString(R.string.filter_any_date)
				: DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
						.format(new Date(selectedBeforeTimestamp));
		filterDrawerBinding.filterDateButton.setText(label);
		filterDrawerBinding.filterClearDateButton.setVisibility(
				selectedBeforeTimestamp == null ? View.GONE : View.VISIBLE);
	}

	private void showDatePicker() {
		final Calendar calendar = Calendar.getInstance();
		if (selectedBeforeTimestamp != null) {
			calendar.setTimeInMillis(selectedBeforeTimestamp);
		}
		new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
			final Calendar selected = Calendar.getInstance();
			selected.set(year, month, dayOfMonth);
			selectedBeforeTimestamp = selected.getTimeInMillis();
			updateDateButton();
			scheduleFilterApply();
		}, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
				calendar.get(Calendar.DAY_OF_MONTH)).show();
	}

	/**
	 * Apply the current controls after the user has stopped changing them for a short while.
	 */
	private void scheduleFilterApply() {
		if (syncingFilterUi || filterApplyRunnable == null || filterDrawerBinding == null) {
			return;
		}
		final View root = filterDrawerBinding.getRoot();
		root.removeCallbacks(filterApplyRunnable);
		root.postDelayed(filterApplyRunnable, FILTER_DEBOUNCE_MS);
	}

	private void applyFiltersFromUi() {
		if (filterDrawerBinding == null) {
			return;
		}
		final Integer shorterThanMinutes = durationValue(
				filterDrawerBinding.filterShorterThanSpinner.getSelectedItemPosition());
		final Integer longerThanMinutes = durationValue(
				filterDrawerBinding.filterLongerThanSpinner.getSelectedItemPosition());

		final FeedFilter filter = FeedFilter.getInstance();
        synchronized (filter) {
            filter.setBeforeTimestamp(selectedBeforeTimestamp);
            filter.setUnwatchedOnly(filterDrawerBinding.filterUnwatchedCheckbox.isChecked());
            filter.setPartiallyWatchedOnly(filterDrawerBinding.filterPartiallyWatchedCheckbox.isChecked());
            filter.setMaxDurationMinutes(shorterThanMinutes);
            filter.setMinDurationMinutes(longerThanMinutes);
            filter.setTitleQuery(filterDrawerBinding.filterTitleEdit.getText().toString());
        }
		refreshFilteredTabs();
		requireActivity().invalidateOptionsMenu();
	}

	public void resetFeedFilters() {
		FeedFilter.getInstance().clear();
		if (filterApplyRunnable != null && filterDrawerBinding != null) {
			filterDrawerBinding.getRoot().removeCallbacks(filterApplyRunnable);
		}
		syncFilterDrawerFromState();
		refreshFilteredTabs();
		requireActivity().invalidateOptionsMenu();
	}

	private void refreshFilteredTabs() {
		if (videosPagerAdapter != null) {
			videosPagerAdapter.refreshFeedTabs();
		}
	}

	/**
	 * Show the filter drawer section matching the currently selected tab: the feed filters for
	 * database-backed tabs, the trending data source selector for the Trending tab.
	 */
	private void updateFilterDrawerContent() {
		if (filterDrawerBinding == null || fragmentBinding == null || videosPagerAdapter == null) {
			return;
		}
		final VideosGridFragment fragment = videosPagerAdapter.getFragmentFrom(
				fragmentBinding.pager.getCurrentItem(), true);
		final boolean trending = fragment instanceof MostPopularVideosFragment;
		final boolean feedFilters = fragment != null && fragment.isFeedFilteringEnabled();
		filterDrawerBinding.feedFilterContent.setVisibility(feedFilters ? View.VISIBLE : View.GONE);
		filterDrawerBinding.trendingFilterContent.setVisibility(trending ? View.VISIBLE : View.GONE);
		filterDrawerBinding.filterResetBar.setVisibility(feedFilters ? View.VISIBLE : View.GONE);
		filterDrawerBinding.filterDrawerTitle.setText(
				trending ? R.string.trending_filter_title : R.string.filter_drawer_title);
		if (trending) {
			syncTrendingFilterFromState();
		}
	}

	/**
	 * Wire the Trending tab's filter panel: the data source selector and the country selector.
	 */
	private void setupTrendingFilterControls() {
		filterDrawerBinding.trendingSourceGroup.setOnCheckedChangeListener((group, checkedId) -> {
			if (syncingFilterUi) {
				return;
			}
			final TrendingSource source = trendingSourceForViewId(checkedId);
			if (source != null && source != SkyTubeApp.getSettings().getTrendingSource()) {
				SkyTubeApp.getSettings().setTrendingSource(source);
				reloadTrendingVideos();
				// Refresh the tab title, which shows the selected data source.
				if (videosPagerAdapter != null) {
					videosPagerAdapter.notifyDataSetChanged();
				}
			}
		});

		final String[] countryCodes = getResources().getStringArray(R.array.country_codes);
		final String[] countryNames = getResources().getStringArray(R.array.country_names);
		final String[] countryNamesWithSystemDefault = new String[countryNames.length];
		System.arraycopy(countryNames, 1, countryNamesWithSystemDefault, 1, countryNames.length - 1);
		countryNamesWithSystemDefault[0] = getString(R.string.system_default_country);
		final ArrayAdapter<String> countryAdapter = new ArrayAdapter<>(requireContext(),
				android.R.layout.simple_spinner_item, countryNamesWithSystemDefault);
		countryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		filterDrawerBinding.trendingCountrySpinner.setAdapter(countryAdapter);
		filterDrawerBinding.trendingCountrySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
			@Override
			public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
				if (syncingFilterUi || position < 0 || position >= countryCodes.length) {
					return;
				}
				final String newCountry = countryCodes[position];
				if (!newCountry.equals(SkyTubeApp.getSettings().getRawContentCountry())) {
					onTrendingCountryChanged(newCountry);
				}
			}

			@Override
			public void onNothingSelected(AdapterView<?> parent) {
			}
		});
	}

	/**
	 * Reflect the persisted trending data source and country in the drawer's controls.
	 */
	private void syncTrendingFilterFromState() {
		if (filterDrawerBinding == null) {
			return;
		}
		syncingFilterUi = true;
		try {
			filterDrawerBinding.trendingSourceGroup.check(
					trendingViewIdForSource(SkyTubeApp.getSettings().getTrendingSource()));

			final String[] countryCodes = getResources().getStringArray(R.array.country_codes);
			final String currentCountry = SkyTubeApp.getSettings().getRawContentCountry();
			int position = 0;
			for (int i = 0; i < countryCodes.length; i++) {
				if (countryCodes[i].equals(currentCountry)) {
					position = i;
					break;
				}
			}
			filterDrawerBinding.trendingCountrySpinner.setSelection(position);
		} finally {
			syncingFilterUi = false;
		}
	}

	@Nullable
	private TrendingSource trendingSourceForViewId(int viewId) {
		if (viewId == R.id.trending_source_trending) {
			return TrendingSource.TRENDING;
		} else if (viewId == R.id.trending_source_podcasts) {
			return TrendingSource.PODCASTS;
		} else if (viewId == R.id.trending_source_gaming) {
			return TrendingSource.GAMING;
		} else if (viewId == R.id.trending_source_movies_and_shows) {
			return TrendingSource.MOVIES_AND_SHOWS;
		} else if (viewId == R.id.trending_source_music) {
			return TrendingSource.MUSIC;
		}
		return null;
	}

	private int trendingViewIdForSource(TrendingSource source) {
		switch (source) {
			case PODCASTS:
				return R.id.trending_source_podcasts;
			case GAMING:
				return R.id.trending_source_gaming;
			case MOVIES_AND_SHOWS:
				return R.id.trending_source_movies_and_shows;
			case MUSIC:
				return R.id.trending_source_music;
			case TRENDING:
			default:
				return R.id.trending_source_trending;
		}
	}

	/**
	 * Persist a country selection made in the Trending tab's filter panel and apply it.
	 */
	private void onTrendingCountryChanged(String countryCode) {
		SkyTubeApp.getSettings().setContentCountry(countryCode);
		NewPipeService.setCountry(countryCode);
		EventBus.getInstance().notifyMainTabChanged(EventBus.SettingChange.CONTENT_COUNTRY);
	}

	/**
	 * Reload the Trending tab from its currently selected data source, discarding any request
	 * which is still in flight.
	 */
	private void reloadTrendingVideos() {
		if (videosPagerAdapter == null) {
			return;
		}
		final VideosGridFragment fragment = videosPagerAdapter.createOrGetFromCache(
				MOST_POPULAR_VIDEOS_FRAGMENT, false);
		if (fragment != null) {
			fragment.reloadVideos();
		}
	}

	/**
	 * Refresh the SubscriptionsFeedFragment's feed.
	 */
	public void refreshSubscriptionsFeedVideos() {
		SubscriptionsFeedFragment subscriptionsFeedFragment = (SubscriptionsFeedFragment) videosPagerAdapter.createOrGetFromCache(SUBSCRIPTIONS_FEED_FRAGMENT, false);
		if (subscriptionsFeedFragment != null) {
			subscriptionsFeedFragment.refreshFeedFromCache();
		}
	}
}