/*
 * SkyTube
 * Copyright (C) 2018  Ramon Mifsud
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

package free.rm.skytube.gui.businessobjects;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.List;
import java.util.Set;

import free.rm.skytube.R;
import free.rm.skytube.databinding.SubsYoutubeImportDialogListBinding;
import free.rm.skytube.gui.businessobjects.adapters.MultiSelectListPreferenceAdapter;

/**
 * A dialog builder that displays a lists items, allows to user to select multiple items and can
 * select/deselect all items.
 *
 * <p>Subclasses can optionally show "Add" / "Remove" action buttons below the list by calling
 * {@link #setupActionButtons(CharSequence, Runnable, CharSequence, Runnable)}.  These buttons
 * live inside the dialog's custom view (not the dialog button bar), so clicking them does not
 * dismiss the dialog.</p>
 */
public class MultiSelectListPreferenceDialog extends SkyTubeMaterialDialog {

	private MultiSelectListPreferenceAdapter listAdapter;
	private SubsYoutubeImportDialogListBinding binding;

	// Optional action button configuration (applied in buildContentView)
	private CharSequence addButtonText;
	private Runnable addButtonAction;
	private CharSequence removeButtonText;
	private Runnable removeButtonAction;


	public MultiSelectListPreferenceDialog(@NonNull Context context) {
		super(context);

		// set the custom view to be placed inside this dialog
		customView(R.layout.subs_youtube_import_dialog_list, false);
	}


	public MultiSelectListPreferenceDialog(@NonNull Context context, List<MultiSelectListPreferenceItem> items) {
		this(context);
		setItems(items);
	}


	/**
	 * Set items to be displayed in this dialog.
	 *
	 * @param items A list of items to be displayed.
	 */
	public void setItems(List<MultiSelectListPreferenceItem> items) {
		listAdapter = new MultiSelectListPreferenceAdapter(items);
	}


	/**
	 * Add an item to this adapter.  Will fail if the item has already been added.
	 *
	 * @param item  Item to add.
	 *
	 * @return True if successful; false if the item is already stored in this adapter.
	 */
	public boolean addItem(MultiSelectListPreferenceItem item) {
		return listAdapter.addItem(item);
	}


	/**
	 * Configures optional "Add" and "Remove" buttons shown below the list.  Either button can
	 * be omitted by passing {@code null} for its text.  These buttons are part of the custom
	 * view, so clicking them does not dismiss the dialog.
	 *
	 * @param addText     Text for the "Add" button, or {@code null} to hide it.
	 * @param onAdd       Action to run when "Add" is clicked.
	 * @param removeText  Text for the "Remove" button, or {@code null} to hide it.
	 * @param onRemove    Action to run when "Remove" is clicked.
	 */
	protected void setupActionButtons(@Nullable CharSequence addText, @Nullable Runnable onAdd,
									  @Nullable CharSequence removeText, @Nullable Runnable onRemove) {
		this.addButtonText = addText;
		this.addButtonAction = onAdd;
		this.removeButtonText = removeText;
		this.removeButtonAction = onRemove;
	}


	/**
	 * Re-attaches the adapter to the RecyclerView.  Call this after {@link #setItems(List)} to
	 * refresh the list while the dialog is showing.
	 */
	protected void refreshList() {
		if (binding != null && listAdapter != null) {
			binding.channelList.setAdapter(listAdapter);
		}
	}


	@Override
	protected View buildContentView() {
		View view = super.buildContentView();
		if (view != null && listAdapter != null) {
			binding = SubsYoutubeImportDialogListBinding.bind(view);

			binding.channelList.setAdapter(listAdapter);
			binding.channelList.setLayoutManager(new LinearLayoutManager(context));
			binding.selectAllButton.setOnClickListener(v -> listAdapter.selectAll());
			binding.selectNoneButton.setOnClickListener(v -> listAdapter.selectNone());

			// Configure optional action buttons below the list
			if (addButtonText != null || removeButtonText != null) {
				binding.actionButtonsRow.setVisibility(View.VISIBLE);

				if (addButtonText != null) {
					binding.addButton.setText(addButtonText);
					binding.addButton.setVisibility(View.VISIBLE);
					binding.addButton.setOnClickListener(v -> {
						if (addButtonAction != null) {
							addButtonAction.run();
						}
					});
				} else {
					binding.addButton.setVisibility(View.GONE);
				}

				if (removeButtonText != null) {
					binding.removeButton.setText(removeButtonText);
					binding.removeButton.setVisibility(View.VISIBLE);
					binding.removeButton.setOnClickListener(v -> {
						if (removeButtonAction != null) {
							removeButtonAction.run();
						}
					});
				} else {
					binding.removeButton.setVisibility(View.GONE);
				}
			}
		}

		return view;
	}


	/**
	 * @return A set of items that are selected/checked by the user.
	 */
	public List<MultiSelectListPreferenceItem> getSelectedItems() {
		return listAdapter.getSelectedItems();
	}


	/**
	 * @return A set of items that are selected/checked by the user.
	 */
	public Set<String> getSelectedItemsIds() {
		return listAdapter.getSelectedItemsIds();
	}

}
