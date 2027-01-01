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
import android.content.DialogInterface;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import free.rm.skytube.R;

/**
 * Material dialog for SkyTube in which the theme colors are pre-set for convenience.
 *
 * <p>This is a fluent wrapper around {@link MaterialAlertDialogBuilder} that mirrors the
 * API of the former afollestad material-dialogs library, to ease migration.</p>
 */
public class SkyTubeMaterialDialog {

	/**
	 * Callback invoked when a dialog button is clicked.
	 */
	public interface SingleButtonCallback {
		void onClick(@NonNull AlertDialog dialog, @NonNull DialogAction which);
	}

	/**
	 * Identifies which dialog button was clicked.
	 */
	public enum DialogAction {
		POSITIVE, NEGATIVE, NEUTRAL
	}

	/**
	 * Callback invoked when the user confirms an input dialog.
	 */
	public interface InputCallback {
		void onInput(@NonNull AlertDialog dialog, @Nullable CharSequence input);
	}

	protected final Context context;
	protected final MaterialAlertDialogBuilder builder;

	// Button state
	protected CharSequence positiveText;
	protected CharSequence negativeText;
	protected CharSequence neutralText;
	protected SingleButtonCallback onPositiveCallback;
	protected SingleButtonCallback onNegativeCallback;
	protected SingleButtonCallback onNeutralCallback;
	protected DialogInterface.OnCancelListener cancelListener;

	// Dialog behavior
	protected boolean autoDismiss = true;

	// Custom view
	protected View customView;

	// Input dialog state
	protected String inputHint;
	protected String inputPrefill;
	protected InputCallback inputCallback;
	protected int inputType = InputType.TYPE_CLASS_TEXT;
	protected EditText inputEditText;

	// Checkbox prompt state
	protected int checkBoxPromptRes = 0;
	protected boolean checkBoxPromptChecked = false;
	protected android.widget.CompoundButton.OnCheckedChangeListener checkBoxPromptListener;
	protected CheckBox promptCheckBox;

	// Progress state
	protected boolean showProgress = false;

	// Adapter state (for list dialogs)
	protected RecyclerView.Adapter<?> adapter;
	protected RecyclerView.LayoutManager layoutManager;

	public SkyTubeMaterialDialog(@NonNull Context context) {
		this.context = context;
		this.builder = new MaterialAlertDialogBuilder(context);

		// Default button texts (matching the old SkyTubeMaterialDialog defaults)
		this.positiveText = context.getString(R.string.ok);
		this.negativeText = context.getString(R.string.cancel);
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — title / content
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog title(@StringRes int titleRes) {
		builder.setTitle(titleRes);
		return this;
	}

	public SkyTubeMaterialDialog content(@StringRes int contentRes) {
		builder.setMessage(contentRes);
		return this;
	}

	public SkyTubeMaterialDialog content(@Nullable CharSequence content) {
		builder.setMessage(content);
		return this;
	}

	public SkyTubeMaterialDialog content(@StringRes int contentRes, Object... formatArgs) {
		builder.setMessage(context.getString(contentRes, formatArgs));
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — buttons
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog positiveText(@StringRes int textRes) {
		this.positiveText = textRes != 0 ? context.getString(textRes) : null;
		return this;
	}

	public SkyTubeMaterialDialog positiveText(@Nullable CharSequence text) {
		this.positiveText = text;
		return this;
	}

	public SkyTubeMaterialDialog negativeText(@StringRes int textRes) {
		this.negativeText = textRes != 0 ? context.getString(textRes) : null;
		return this;
	}

	public SkyTubeMaterialDialog negativeText(@Nullable CharSequence text) {
		this.negativeText = text;
		return this;
	}

	public SkyTubeMaterialDialog neutralText(@StringRes int textRes) {
		this.neutralText = textRes != 0 ? context.getString(textRes) : null;
		return this;
	}

	public SkyTubeMaterialDialog onPositive(@Nullable SingleButtonCallback callback) {
		this.onPositiveCallback = callback;
		return this;
	}

	public SkyTubeMaterialDialog onNeutral(@Nullable SingleButtonCallback callback) {
		this.onNeutralCallback = callback;
		return this;
	}

	/**
	 * Sets the callback for when the dialog is cancelled (via negative button, back press,
	 * or tapping outside).  Both the negative button click and the cancel event will
	 * invoke the given callback.
	 */
	public SkyTubeMaterialDialog onNegativeOrCancel(@NonNull DialogInterface.OnCancelListener callback) {
		this.onNegativeCallback = (dialog, action) -> callback.onCancel(dialog);
		this.cancelListener = callback;
		return this;
	}

	public SkyTubeMaterialDialog cancelListener(@Nullable DialogInterface.OnCancelListener listener) {
		this.cancelListener = listener;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — behavior
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog cancelable(boolean cancelable) {
		builder.setCancelable(cancelable);
		return this;
	}

	public SkyTubeMaterialDialog autoDismiss(boolean autoDismiss) {
		this.autoDismiss = autoDismiss;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — custom view
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog customView(@NonNull View view, boolean wrapInScrollView) {
		this.customView = view;
		return this;
	}

	public SkyTubeMaterialDialog customView(@androidx.annotation.LayoutRes int layoutRes, boolean wrapInScrollView) {
		this.customView = LayoutInflater.from(context).inflate(layoutRes, null);
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — input dialog
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog inputType(int inputType) {
		this.inputType = inputType;
		return this;
	}

	public SkyTubeMaterialDialog input(@Nullable String hint, @Nullable String prefill,
									   boolean allowEmptyInput, @NonNull InputCallback callback) {
		this.inputHint = hint;
		this.inputPrefill = prefill;
		this.inputCallback = callback;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — checkbox prompt
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog checkBoxPromptRes(@StringRes int promptRes, boolean checked,
												   @Nullable android.widget.CompoundButton.OnCheckedChangeListener listener) {
		this.checkBoxPromptRes = promptRes;
		this.checkBoxPromptChecked = checked;
		this.checkBoxPromptListener = listener;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — progress
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog progress(boolean show, int max) {
		this.showProgress = show;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Fluent API — list adapter
	////////////////////////////////////////////////////////////////////////////////////////////////

	public SkyTubeMaterialDialog adapter(@NonNull RecyclerView.Adapter<?> adapter,
									 @Nullable RecyclerView.LayoutManager layoutManager) {
		this.adapter = adapter;
		this.layoutManager = layoutManager;
		return this;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Build / show
	////////////////////////////////////////////////////////////////////////////////////////////////

	/**
	 * Builds the custom content view if any special content (input, checkbox, progress,
	 * adapter) has been configured.
	 */
	@Nullable
	protected View buildContentView() {
		// If a custom view was explicitly set, use it
		if (customView != null) {
			return customView;
		}

		// If an adapter was set, create a RecyclerView
		if (adapter != null) {
			RecyclerView recyclerView = new RecyclerView(context);
			recyclerView.setAdapter(adapter);
			recyclerView.setLayoutManager(layoutManager != null
					? layoutManager
					: new androidx.recyclerview.widget.LinearLayoutManager(context));
			return recyclerView;
		}

		// If input, checkbox, or progress is needed, build a container view
		boolean needsContainer = inputCallback != null || checkBoxPromptRes != 0 || showProgress;
		if (!needsContainer) {
			return null;
		}

		LinearLayout container = new LinearLayout(context);
		container.setOrientation(LinearLayout.VERTICAL);
		int padding = (int) (context.getResources().getDisplayMetrics().density * 20);
		container.setPadding(padding, padding / 2, padding, 0);

		if (showProgress) {
			ProgressBar progressBar = new ProgressBar(context);
			container.addView(progressBar, new LinearLayout.LayoutParams(
					LinearLayout.LayoutParams.WRAP_CONTENT,
					LinearLayout.LayoutParams.WRAP_CONTENT));
		}

		if (inputCallback != null) {
			inputEditText = new EditText(context);
			inputEditText.setInputType(inputType);
			if (inputHint != null) {
				inputEditText.setHint(inputHint);
			}
			if (inputPrefill != null) {
				inputEditText.setText(inputPrefill);
				inputEditText.setSelection(inputPrefill.length());
			}
			container.addView(inputEditText, new LinearLayout.LayoutParams(
					LinearLayout.LayoutParams.MATCH_PARENT,
					LinearLayout.LayoutParams.WRAP_CONTENT));
		}

		if (checkBoxPromptRes != 0) {
			promptCheckBox = new CheckBox(context);
			promptCheckBox.setText(checkBoxPromptRes);
			promptCheckBox.setChecked(checkBoxPromptChecked);
			if (checkBoxPromptListener != null) {
				promptCheckBox.setOnCheckedChangeListener(checkBoxPromptListener);
			}
			container.addView(promptCheckBox, new LinearLayout.LayoutParams(
					LinearLayout.LayoutParams.MATCH_PARENT,
					LinearLayout.LayoutParams.WRAP_CONTENT));
		}

		return container;
	}

	/**
	 * Builds the dialog, applying all accumulated configuration.
	 */
	public AlertDialog build() {
		// Set custom content view if needed
		View contentView = buildContentView();
		if (contentView != null) {
			builder.setView(contentView);
		}

		// Set button texts and callbacks
		if (positiveText != null && positiveText.length() > 0) {
			builder.setPositiveButton(positiveText, (d, which) -> {
				if (onPositiveCallback != null) {
					onPositiveCallback.onClick((AlertDialog) d, DialogAction.POSITIVE);
				}
			});
		}

		if (negativeText != null && negativeText.length() > 0) {
			builder.setNegativeButton(negativeText, (d, which) -> {
				if (onNegativeCallback != null) {
					onNegativeCallback.onClick((AlertDialog) d, DialogAction.NEGATIVE);
				}
			});
		}

		if (neutralText != null && neutralText.length() > 0) {
			builder.setNeutralButton(neutralText, (d, which) -> {
				if (onNeutralCallback != null) {
					onNeutralCallback.onClick((AlertDialog) d, DialogAction.NEUTRAL);
				}
			});
		}

		AlertDialog dialog = builder.create();

		if (cancelListener != null) {
			dialog.setOnCancelListener(cancelListener);
		}

		// Set up post-show button listener overrides (for autoDismiss=false and/or input handling)
		if (!autoDismiss || inputCallback != null) {
			dialog.setOnShowListener(d -> {
				AlertDialog alertDialog = (AlertDialog) d;
				if (inputCallback != null) {
					// Override positive button to pass input text to the input callback
					alertDialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
						CharSequence inputText = inputEditText != null ? inputEditText.getText() : null;
						if (autoDismiss) {
							alertDialog.dismiss();
						}
						inputCallback.onInput(alertDialog, inputText);
					});
				} else if (!autoDismiss) {
					overrideButtonListeners(alertDialog);
				}
			});
		}

		return dialog;
	}

	/**
	 * Overrides the button click listeners to prevent auto-dismissal.
	 */
	private void overrideButtonListeners(AlertDialog dialog) {
		if (positiveText != null && positiveText.length() > 0 && onPositiveCallback != null) {
			dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v ->
					onPositiveCallback.onClick(dialog, DialogAction.POSITIVE));
		}
		if (negativeText != null && negativeText.length() > 0 && onNegativeCallback != null) {
			dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v ->
					onNegativeCallback.onClick(dialog, DialogAction.NEGATIVE));
		}
		if (neutralText != null && neutralText.length() > 0 && onNeutralCallback != null) {
			dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(v ->
					onNeutralCallback.onClick(dialog, DialogAction.NEUTRAL));
		}
	}

	/**
	 * Builds and shows the dialog.
	 *
	 * @return The shown dialog.
	 */
	public AlertDialog show() {
		AlertDialog d = build();
		d.show();
		return d;
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Accessors
	////////////////////////////////////////////////////////////////////////////////////////////////

	/**
	 * @return The context used to create this dialog.
	 */
	public Context getContext() {
		return context;
	}

	/**
	 * @return True if the prompt checkbox is checked.
	 */
	public boolean isPromptCheckBoxChecked() {
		return promptCheckBox != null && promptCheckBox.isChecked();
	}
}
