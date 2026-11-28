package free.rm.skytube.businessobjects.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.skytube.components.utils.SQLiteHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import free.rm.skytube.R;
import free.rm.skytube.app.Settings;
import free.rm.skytube.app.SkyTubeApp;
import free.rm.skytube.businessobjects.AsyncTaskParallel;
import free.rm.skytube.businessobjects.FeedFilter;
import free.rm.skytube.businessobjects.JsonSerializer;
import free.rm.skytube.businessobjects.Logger;
import free.rm.skytube.businessobjects.Sponsorblock.SBTasks;
import free.rm.skytube.businessobjects.Sponsorblock.SBVideoInfo;
import free.rm.skytube.businessobjects.YouTube.POJOs.CardData;
import free.rm.skytube.businessobjects.YouTube.POJOs.YouTubeVideo;
import free.rm.skytube.businessobjects.YouTube.newpipe.VideoId;
import free.rm.skytube.businessobjects.interfaces.OrderableDatabase;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;

/**
 * A database (DB) that stores user's downloaded videos.
 */
public class DownloadedVideosDb extends CardEventEmitterDatabase implements OrderableDatabase {
    private final static String TAG = "DownloadedVideosDb";

    public static class Status {
        final Uri uri;
        final Uri audioUri;
        final boolean disappeared;
        final VideoId videoId;

        public Status(VideoId videoId,Uri uri, Uri audioUri, boolean disappeared) {
            this.uri = uri;
            this.audioUri = audioUri;
            this.disappeared = disappeared;
            this.videoId = videoId;
        }

        public Uri getUri() {
            return uri;
        }

        public File getLocalVideoFile() {
            if (uri != null) {
                return new File(uri.getPath());
            }
            return null;
        }

        public File getLocalAudioFile() {
            if (audioUri != null) {
                return new File(audioUri.getPath());
            }
            return null;
        }

        public File getParentFolder() {
            File localFile = getLocalVideoFile();
            if (localFile == null) {
                localFile = getLocalAudioFile();
            }
            return localFile != null ? localFile.getParentFile() : null;
        }

        public long getLocalSize() {
            File video = getLocalVideoFile();
            File audio = getLocalAudioFile();
            return (video != null ? video.length() : 0) + (audio != null ? audio.length() : 0);
        }
        public Uri getAudioUri() {
            return audioUri;
        }

        public boolean isDisappeared() {
            return disappeared;
        }

        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("Status{");
            if (uri != null) {
                sb.append("uri=").append(uri);
            }
            if (audioUri != null) {
                sb.append(", audioUri=").append(audioUri);
            }
            sb.append(", disappeared=").append(disappeared);
            sb.append('}');
            return sb.toString();
        }

        public VideoId getVideoId() {
            return videoId;
        }
    }

    public static class FileDeletionFailed extends Exception {
        String path;

        FileDeletionFailed(String path) {
            super("File deletion failed for " + path);
            this.path = path;
        }

        public String getPath() {
            return path;
        }
    }

    private static volatile DownloadedVideosDb downloadsDb = null;

    private final JsonSerializer jsonSerializer = new JsonSerializer();

    public static synchronized DownloadedVideosDb getVideoDownloadsDb() {
        if (downloadsDb == null) {
            downloadsDb = new DownloadedVideosDb();
        }

        return downloadsDb;
    }

    private DownloadedVideosDb() {
    }

    /**
     * Get downloaded videos which match the active feed filters.  The filters are part of the SQL
     * query, so they are applied by the database rather than to an already loaded list.
     */
    public List<YouTubeVideo> getDownloadedVideos(FeedFilter feedFilter) {
        SkyTubeApp.nonUiThread();

        final Query query = buildDownloadedVideosQuery(feedFilter);
        try (Cursor cursor = getReadableDatabase().rawQuery(query.sql, query.args)) {
            List<YouTubeVideo> videos = new ArrayList<>();

            if (cursor.moveToNext()) {
                final int videoIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_YOUTUBE_VIDEO);
                do {
                    final byte[] blob = cursor.getBlob(videoIdx);
                    videos.add(jsonSerializer.fromPersistedVideoJson(blob).updatePublishTimestampFromDate());
                } while (cursor.moveToNext());
            }
            return videos;
        }
    }

    static Query buildDownloadedVideosQuery(FeedFilter feedFilter) {
        final List<String> args = new ArrayList<>();
        final String conditions = feedFilter == null ? "" : feedFilter.buildSqlWhere("d", args);
        final String selection = conditions.isEmpty() ? "" : " WHERE (" + conditions + ")";
        final String sql = String.format("SELECT d.%1$s,d.%2$s FROM %3$s d%4$s ORDER BY d.%2$s DESC",
                DownloadedVideosTable.COL_YOUTUBE_VIDEO, DownloadedVideosTable.COL_ORDER,
                DownloadedVideosTable.TABLE_NAME, selection);
        return new Query(sql, args.toArray(new String[0]));
    }

    static final class Query {
        final String sql;
        final String[] args;

        private Query(String sql, String[] args) {
            this.sql = sql;
            this.args = args;
        }
    }

    private static void putFilterValues(ContentValues values, YouTubeVideo video) {
        video.updatePublishTimestampFromDate();
        if (video.getTitle() == null) {
            values.putNull(DownloadedVideosTable.COL_TITLE.name());
        } else {
            values.put(DownloadedVideosTable.COL_TITLE.name(), video.getTitle());
        }
        values.put(DownloadedVideosTable.COL_DURATION.name(), video.getDurationInSeconds());
        final Long publishTimestamp = video.getPublishTimestamp();
        values.put(DownloadedVideosTable.COL_PUBLISH_TIME.name(), publishTimestamp == null ? 0L : publishTimestamp);
    }

    /**
     * Fill the flat filter columns for downloads which were stored before those columns existed.
     */
    static void populateFilterColumns(SQLiteDatabase db) {
        final JsonSerializer serializer = new JsonSerializer();
        final String query = String.format("SELECT %1$s,%2$s FROM %3$s",
                DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID, DownloadedVideosTable.COL_YOUTUBE_VIDEO,
                DownloadedVideosTable.TABLE_NAME);
        try (Cursor cursor = db.rawQuery(query, null)) {
            final int idIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID);
            final int videoIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_YOUTUBE_VIDEO);
            while (cursor.moveToNext()) {
                final YouTubeVideo video = serializer.fromPersistedVideoJson(cursor.getBlob(videoIdx));
                if (video == null) {
                    continue;
                }
                final ContentValues values = new ContentValues();
                putFilterValues(values, video);
                db.update(DownloadedVideosTable.TABLE_NAME, values,
                        DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?",
                        new String[]{cursor.getString(idIdx)});
            }
        }
    }

    /**
     * Get the statuses of downloaded videos which have been fully watched. The playback status is
     * joined in SQL, so only the videos that need cleaning are loaded.
     *
     * @return List of Status
     */
    public List<Status> getWatchedDownloadedVideosStatuses() {
        SkyTubeApp.nonUiThread();

        try (Cursor cursor = getReadableDatabase().rawQuery(DownloadedVideosTable.QUERY_WATCHED_STATUSES, new String[0])) {
            List<Status> statuses = new ArrayList<>();
            final int idIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID);
            final int fileUriIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_FILE_URI);
            final int audioUriIdx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_AUDIO_FILE_URI);

            while (cursor.moveToNext()) {
                statuses.add(new Status(VideoId.create(cursor.getString(idIdx)),
                        getUri(cursor, fileUriIdx), getUri(cursor, audioUriIdx), false));
            }
            return statuses;
        }
    }

    public SBVideoInfo getDownloadedVideoSponsorblock(String videoId) {
        SkyTubeApp.nonUiThread();
        try (Cursor cursor = getReadableDatabase().query(
                DownloadedVideosTable.TABLE_NAME,
                new String[]{DownloadedVideosTable.COL_SB},
                DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?",
                new String[]{videoId}, null, null, null)) {

            SBVideoInfo result = null;
            if (cursor.moveToNext()) {
                var idx = cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_SB);
                do {
                    final byte[] sbBlob = cursor.getBlob(idx);
                    if (sbBlob == null) {
                        return null;
                    }
                    result = jsonSerializer.fromSponsorBlockJson(new String(sbBlob));
                } while (cursor.moveToNext());
            }

            return result;
        }
    }

    public Single<Boolean> add(YouTubeVideo video, Uri fileUri, Uri audioUri) {
        return Single.fromCallable(() -> {

                    ContentValues values = new ContentValues();
                    values.put(DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID, video.getId());
                    putFilterValues(values, video);
                    values.put(DownloadedVideosTable.COL_YOUTUBE_VIDEO, jsonSerializer.toPersistedVideoJson(video).getBytes());
                    if (fileUri != null) {
                        values.put(DownloadedVideosTable.COL_FILE_URI, fileUri.toString());
                    }
                    if (audioUri != null) {
                        values.put(DownloadedVideosTable.COL_AUDIO_FILE_URI, audioUri.toString());
                    }
                    if (SkyTubeApp.getSettings().isSponsorblockEnabled()) {
                        SBVideoInfo sbInfo = SBTasks.retrieveSponsorblockSegmentsBk(video.getVideoId());
                        values.put(DownloadedVideosTable.COL_SB, jsonSerializer.toPersistedSponsorBlockJson(sbInfo).getBytes());
                    }

                    int order = getMaximumOrderNumber();
                    order++;
                    values.put(DownloadedVideosTable.COL_ORDER, order);

                    return getWritableDatabase().replace(DownloadedVideosTable.TABLE_NAME, null, values) != -1;
                }).subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doOnSuccess(success -> {
                    if (success) {
                        notifyCardAdded(video);
                    }
                });
    }

    /**
     * Remove the filenames of the downloaded video from the database
     *
     * @param videoId
     * @return
     */
    private boolean remove(String videoId) {
        int rowsDeleted = getWritableDatabase().delete(DownloadedVideosTable.TABLE_NAME,
                DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?",
                new String[]{videoId});

        onUpdated();
        return (rowsDeleted >= 0);
    }

    /**
     * Remove local copy of this video, and delete it from the VideoDownloads DB.
     *
     * @return
     */
    public @NonNull Single<Status> removeDownload(Context ctx, VideoId videoId) {
        return Single.fromCallable(() -> {
                    SkyTubeApp.nonUiThread();
                    Status status = getVideoFileStatus(videoId);
                    Log.i(TAG, "removeDownload for " + videoId + " -> " + status);
                    if (status != null) {
                        deleteIfExists(status.getLocalAudioFile());
                        deleteIfExists(status.getLocalVideoFile());
                        remove(videoId.getId());
                        final Settings settings = SkyTubeApp.getSettings();
                        if (settings.isDownloadToSeparateFolders()) {
                            removeParentFolderIfEmpty(status, settings.getDownloadParentFolder());
                        }
                    }
                    return status;
                })
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doOnSuccess(status -> {
                    SkyTubeApp.uiThread();
                    notifyCardDeleted(videoId);
                })
                .doOnError(exception -> {
                    displayGenericError(ctx, exception);
                });
    }

    private void removeParentFolderIfEmpty(Status file, File downloadParentFolder) {
        File parentFile = file.getParentFolder();
        Log.i(TAG, "removeParentFolderIfEmpty " + parentFile.getAbsolutePath() + " " + parentFile.exists() + " " + parentFile.isDirectory());
        if (parentFile.exists() && parentFile.isDirectory()) {
            if (parentFile.getParentFile().getAbsolutePath().equals(downloadParentFolder.getAbsolutePath())) {
                String[] fileList = parentFile.list();
                Log.i(TAG, "file list is " + Arrays.asList(fileList) + " under " + parentFile.getAbsolutePath());
                if (fileList != null) {
                    if (fileList.length == 0) {
                        // that was the last file in the directory, remove it
                        Log.i(TAG, "now delete it:" + parentFile);
                        parentFile.delete();
                    }
                }
            } else {
                Log.w(TAG, "Download parent folder is " + downloadParentFolder.getAbsolutePath() +
                        " but the file is stored under " + parentFile.getParentFile().getAbsolutePath());
            }
        }
        Log.i(TAG, "exit removeParentFolderIfEmpty");
    }

    /**
     * Returns whether or not the video has been downloaded.
     *
     * @return True if the video was previously saved by the user.
     */
    public Single<Boolean> isVideoDownloaded(@NonNull YouTubeVideo video) {
        return isVideoDownloaded(video.getVideoId());
    }

    /**
     * Returns whether or not the video with the given ID has been downloaded.
     *
     * @return True if the video was previously saved by the user.
     */
    public Single<Boolean> isVideoDownloaded(VideoId video) {
        return Single.fromCallable(() -> {
                    SkyTubeApp.nonUiThread();
                    try (Cursor cursor = getReadableDatabase().query(
                            DownloadedVideosTable.TABLE_NAME,
                            new String[]{DownloadedVideosTable.COL_FILE_URI},
                            DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?",
                            new String[]{video.getId()}, null, null, null)) {

                        boolean isDownloaded = false;
                        if (cursor.moveToNext()) {
                            String uri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_FILE_URI));
                            isDownloaded = uri != null;
                        }
                        return isDownloaded;
                    }
                })
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread());
    }

    private Status getVideoFileStatus(VideoId videoId) {
        try (Cursor cursor = getReadableDatabase().query(
                DownloadedVideosTable.TABLE_NAME,
                new String[]{DownloadedVideosTable.COL_FILE_URI, DownloadedVideosTable.COL_AUDIO_FILE_URI},
                DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?",
                new String[]{videoId.getId()}, null, null, null)) {

            if (cursor.moveToNext()) {
                return new Status(videoId,
                        getUri(cursor, cursor.getColumnIndex(DownloadedVideosTable.COL_FILE_URI)),
                        getUri(cursor, cursor.getColumnIndex(DownloadedVideosTable.COL_AUDIO_FILE_URI)),
                        false);
            }
            return null;
        }
    }

    private Uri getUri(Cursor cursor, int columnIndex) {
        String uri = cursor.getString(columnIndex);
        if (uri != null) {
            return Uri.parse(uri);
        } else {
            return null;
        }
    }

    /**
     * Return a locally saved file URI for the given video, the call ensures, that the file exists currently
     *
     * @param videoId the id of the video
     * @return the status, never null
     */
    private @NonNull
    Single<Status> getVideoFileUriAndValidate(@NonNull VideoId videoId) {
        return Single.fromCallable(() -> {
                    Status downloadStatus = getVideoFileStatus(videoId);
                    if (downloadStatus != null) {
                        File localVideo = downloadStatus.getLocalVideoFile();
                        if (localVideo != null) {
                            if (!localVideo.exists()) {
                                deleteIfExists(downloadStatus.getLocalAudioFile());
                                remove(videoId.getId());
                                return new Status(videoId, null, null, true);
                            }
                        }
                        File localAudio = downloadStatus.getLocalAudioFile();
                        if (localAudio != null) {
                            if (!localAudio.exists()) {
                                deleteIfExists(downloadStatus.getLocalVideoFile());
                                remove(videoId.getId());
                                return new Status(videoId, null, null, true);
                            }
                        }
                        return downloadStatus;
                    }
                    return new Status(videoId, null, null, false);
                }).subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread());
    }

    /**
     * Get the Uri for the local copy of this Video, if the file is missing, or incorrect state, it tries to cleanup,
     * and notifies the user about that error
     *
     * @return Status object - never null
     */
    public @NonNull
    Single<Status> getDownloadedFileStatus(Context context, @NonNull VideoId videoId) {
        return getVideoFileUriAndValidate(videoId).onErrorReturn(error -> {
            displayGenericError(context, error);
            return new Status(videoId, null, null, true);
        });
    }

    private void displayGenericError(Context context, Throwable exception) {
        if (exception instanceof FileDeletionFailed) {
            displayError(context, (FileDeletionFailed) exception);
        } else {
            Log.e(TAG, "Exception : " + exception.getMessage(), exception);
        }
    }

    private void displayError(Context context, DownloadedVideosDb.FileDeletionFailed fileDeletionFailed) {
        Logger.e(this, "Unable to delete file : %s", fileDeletionFailed.getPath());
        Toast.makeText(context, context.getString(R.string.unable_to_delete_file, fileDeletionFailed.getPath()), Toast.LENGTH_LONG).show();
    }

    private void deleteIfExists(File file) throws FileDeletionFailed {
        if (file != null && file.exists()) {
            Log.i(TAG, "File exists " + file.getAbsolutePath());
            if (!file.delete()) {
                throw new FileDeletionFailed(file.getAbsolutePath());
            }
        }
    }

    private synchronized void onUpdated() {
    }

    /**
     * When a Video in the Downloads tab is drag & dropped to a new position, this will be
     * called with the new updated list of videos. Since the videos are displayed in descending order,
     * the first video in the list will have the highest number.
     *
     * @param videos List of Videos to update their order.
     */
    @Override
    public void updateOrder(List<CardData> videos) {
        int order = videos.size();

        for (CardData video : videos) {
            ContentValues cv = new ContentValues();
            cv.put(DownloadedVideosTable.COL_ORDER, order--);
            getWritableDatabase().update(DownloadedVideosTable.TABLE_NAME, cv, DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID + " = ?", new String[]{video.getId()});
        }
    }

    /**
     * @return The total number of bookmarked videos.
     */
    public Single<Integer> getTotalCount() {
        return Single.fromCallable(() ->
                SQLiteHelper.executeQueryForInteger(getReadableDatabase(), DownloadedVideosTable.COUNT_ALL, 0)
        ).subscribeOn(Schedulers.io());
    }

    /**
     * @return The maximum of the order number - which could be different from the number of downloaded files, in case some of them are deleted.
     */
    private int getMaximumOrderNumber() {
        try (Cursor cursor = getReadableDatabase().rawQuery(DownloadedVideosTable.MAXIMUM_ORDER_QUERY, null)) {
            int totalDownloads = 0;

            if (cursor.moveToFirst()) {
                totalDownloads = cursor.getInt(0);
            }

            return totalDownloads;
        }
    }

    /**
     * AsyncTask to remove any videos from the Database whose local files have gone missing.
     */
    public static class RemoveMissingVideosTask extends AsyncTaskParallel<Void, Void, Void> {
        @Override
        protected Void doInBackground(Void... voids) {
            try (Cursor cursor = getVideoDownloadsDb().getReadableDatabase().query(
                    DownloadedVideosTable.TABLE_NAME,
                    new String[]{DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID, DownloadedVideosTable.COL_FILE_URI},
                    null,
                    null, null, null, null)) {

                if (cursor.moveToNext()) {
                    do {
                        String videoId = cursor.getString(cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_YOUTUBE_VIDEO_ID));
                        Uri uri = Uri.parse(cursor.getString(cursor.getColumnIndexOrThrow(DownloadedVideosTable.COL_FILE_URI)));
                        File file = new File(uri.getPath());
                        if (!file.exists()) {
                            getVideoDownloadsDb().remove(videoId);
                        }
                    } while (cursor.moveToNext());
                }
                return null;
            }
        }
    }

}
