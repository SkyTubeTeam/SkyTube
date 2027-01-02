/*
 * SkyTube
 * Copyright (C) 2020  Zsombor Gegesy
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

package free.rm.skytube.app;

import android.content.Context;
import android.net.Uri;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.AudioTrackType;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import free.rm.skytube.R;
import free.rm.skytube.BuildConfig;
import free.rm.skytube.businessobjects.Logger;
import free.rm.skytube.businessobjects.YouTube.VideoStream.VideoQuality;
import free.rm.skytube.businessobjects.YouTube.VideoStream.VideoResolution;

public class StreamSelectionPolicy {
    private final static List<MediaFormat> VIDEO_FORMAT_QUALITY = Arrays.asList(MediaFormat.WEBM, MediaFormat.MPEG_4, MediaFormat.v3GPP);

    private final boolean allowVideoOnly;
    private final VideoResolution maxResolution;
    private final VideoResolution minResolution;
    private final VideoQuality videoQuality;
    private final int sdkInt;
    private final Set<MediaFormat> allowedFormats;
    private final boolean allowHlsFallback;
    private final String preferredAudioLanguage;

    /**
     * Formats allowed when no explicit set is given: the video formats this policy has always
     * supported, plus every audio format (audio streams were never format-filtered before).
     */
    private static final Set<MediaFormat> DEFAULT_ALLOWED_FORMATS = EnumSet.of(
            MediaFormat.MPEG_4, MediaFormat.v3GPP, MediaFormat.WEBM,
            MediaFormat.M4A, MediaFormat.WEBMA, MediaFormat.MP3, MediaFormat.MP2, MediaFormat.OPUS,
            MediaFormat.OGG, MediaFormat.WEBMA_OPUS, MediaFormat.AIFF, MediaFormat.AIF,
            MediaFormat.WAV, MediaFormat.FLAC, MediaFormat.ALAC);

    public StreamSelectionPolicy(boolean allowVideoOnly, VideoResolution maxResolution, VideoResolution minResolution, VideoQuality videoQuality) {
        this(allowVideoOnly, maxResolution, minResolution, videoQuality, Integer.MAX_VALUE, DEFAULT_ALLOWED_FORMATS, false, null);
    }

    public StreamSelectionPolicy(boolean allowVideoOnly, VideoResolution maxResolution, VideoResolution minResolution, VideoQuality videoQuality, int sdkInt) {
        this(allowVideoOnly, maxResolution, minResolution, videoQuality, sdkInt, DEFAULT_ALLOWED_FORMATS, false, null);
    }

    public StreamSelectionPolicy(boolean allowVideoOnly, VideoResolution maxResolution, VideoResolution minResolution, VideoQuality videoQuality, int sdkInt, Set<MediaFormat> allowedFormats) {
        this(allowVideoOnly, maxResolution, minResolution, videoQuality, sdkInt, allowedFormats, false, null);
    }

    public StreamSelectionPolicy(boolean allowVideoOnly, VideoResolution maxResolution, VideoResolution minResolution, VideoQuality videoQuality, int sdkInt, Set<MediaFormat> allowedFormats, String preferredAudioLanguage) {
        this(allowVideoOnly, maxResolution, minResolution, videoQuality, sdkInt, allowedFormats, false, preferredAudioLanguage);
    }

    private StreamSelectionPolicy(boolean allowVideoOnly, VideoResolution maxResolution,
                                  VideoResolution minResolution, VideoQuality videoQuality,
                                  int sdkInt, Set<MediaFormat> allowedFormats,
                                  boolean allowHlsFallback, String preferredAudioLanguage) {
        this.allowVideoOnly = allowVideoOnly;
        this.maxResolution = maxResolution != VideoResolution.RES_UNKNOWN ? maxResolution : null;
        this.minResolution = minResolution != VideoResolution.RES_UNKNOWN ? minResolution : null;
        this.videoQuality = videoQuality;
        this.sdkInt = sdkInt;
        this.allowedFormats = allowedFormats.isEmpty() ? EnumSet.noneOf(MediaFormat.class) : EnumSet.copyOf(allowedFormats);
        this.allowHlsFallback = allowHlsFallback;
        this.preferredAudioLanguage = preferredAudioLanguage;
    }

    public StreamSelectionPolicy withAllowVideoOnly(boolean newValue) {
        return new StreamSelectionPolicy(newValue, maxResolution, minResolution, videoQuality,
                sdkInt, allowedFormats, allowHlsFallback, preferredAudioLanguage);
    }

    /**
     * Returns a new policy that falls back to the HLS manifest of the video when no progressive
     * or adaptive stream can be selected.
     *
     * <p>YouTube's player responses do not always contain muxed ({@code formats}) streams, and
     * a video-only stream is useless without a separate audio track. In such cases the HLS
     * manifest is the only stream that is guaranteed to contain both video and audio.</p>
     *
     * @param newValue whether the HLS manifest should be used as a last resort
     * @return a new {@code StreamSelectionPolicy}
     */
    public StreamSelectionPolicy withHlsFallback(boolean newValue) {
        return new StreamSelectionPolicy(allowVideoOnly, maxResolution, minResolution, videoQuality,
                sdkInt, allowedFormats, newValue, preferredAudioLanguage);
    }

    /**
     * Returns a new policy that forces selection of the given
     * {@link VideoResolution} by setting both min and max resolution to {@code res}.
     *
     * @param res the exact resolution to enforce during stream selection
     * @return a new {@code StreamSelectionPolicy} restricted to {@code res}
     */
    public StreamSelectionPolicy withResolution(VideoResolution res) {
        return new StreamSelectionPolicy(allowVideoOnly, res, res, videoQuality,
                sdkInt, allowedFormats, allowHlsFallback, preferredAudioLanguage);
    }

    /**
     * Returns a new policy that prefers the given audio language when an audio stream has to be
     * picked for a video-only stream.  The preferred language wins over the "original" track,
     * but only among the streams this device can actually decode.
     *
     * @param newPreferredAudioLanguage language code (for example {@code "en"}), or {@code null}
     * @return a new {@code StreamSelectionPolicy}
     */
    public StreamSelectionPolicy withLanguage(String newPreferredAudioLanguage) {
        return new StreamSelectionPolicy(allowVideoOnly, maxResolution, minResolution, videoQuality,
                sdkInt, allowedFormats, allowHlsFallback, newPreferredAudioLanguage);
    }

    public String getPreferredAudioLanguage() {
        return preferredAudioLanguage;
    }

    public StreamSelection select(StreamInfo streamInfo) {
        logStreamInfoDetails(streamInfo);
        VideoStreamWithResolution videoStreamWithResolution = pickVideo(streamInfo);
        if (videoStreamWithResolution != null) {
            if (videoStreamWithResolution.videoStream.isVideoOnly()) {
                AudioStream audioStream = pickAudio(streamInfo);
                if (audioStream != null) {
                    return new StreamSelection(videoStreamWithResolution.videoStream, videoStreamWithResolution.resolution, audioStream);
                }
                Logger.i(this, "Video-only stream selected, but no audio stream is available");
            } else {
                return new StreamSelection(videoStreamWithResolution.videoStream, videoStreamWithResolution.resolution, null);
            }
        }

        if (allowHlsFallback) {
            final String hlsUrl = streamInfo.getHlsUrl();
            if (hlsUrl != null && !hlsUrl.isEmpty()) {
                Logger.i(this, "No playable video stream found, falling back to HLS: %s", hlsUrl);
                return StreamSelection.forHls(hlsUrl);
            }
        }
        Logger.i(this, "No playable stream found, hls fallback enabled: %s", allowHlsFallback);
        return null;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder("StreamSelectionPolicy{");
        sb.append("allowVideoOnly=").append(allowVideoOnly);
        if (maxResolution != null) {
            sb.append(", maxResolution=").append(maxResolution);
        }
        if (minResolution != null) {
            sb.append(", minResolution=").append(minResolution);
        }
        sb.append(", videoQuality=").append(videoQuality);
        sb.append(", sdkInt=").append(sdkInt);
        if (!allowedFormats.equals(DEFAULT_ALLOWED_FORMATS)) {
            sb.append(", formats=").append(allowedFormats);
        }
        sb.append(", allowHlsFallback=").append(allowHlsFallback);
        if (preferredAudioLanguage != null) {
            sb.append(", preferredAudioLanguage=").append(preferredAudioLanguage);
        }
        sb.append('}');
        return sb.toString();
    }

    public String getErrorMessage(Context context) {
        String min = "*";
        String max = "*";
        if (minResolution != null) {
            min = minResolution.name();
        }
        if (maxResolution != null) {
            max = maxResolution.name();
        }
        return context.getString(R.string.video_stream_not_found_with_request_resolution, min, max);
    }

    /**
     * Builds a human-readable explanation of why no stream could be selected for the given
     * {@link StreamInfo}.  Intended for diagnostics when a download (or playback) cannot start.
     */
    public String getSelectionFailureDetails(StreamInfo streamInfo) {
        StringBuilder sb = new StringBuilder();
        sb.append("Selection policy:\n");
        sb.append("- allowVideoOnly: ").append(allowVideoOnly).append('\n');
        sb.append("- minResolution: ").append(minResolution != null ? minResolution.name() : "*").append('\n');
        sb.append("- maxResolution: ").append(maxResolution != null ? maxResolution.name() : "*").append('\n');
        sb.append("- videoQuality: ").append(videoQuality).append('\n');
        sb.append("- sdkInt: ").append(sdkInt).append('\n');
        if (!allowedFormats.equals(DEFAULT_ALLOWED_FORMATS)) {
            sb.append("- allowedFormats: ").append(allowedFormats).append('\n');
        }
        sb.append("- allowHlsFallback: ").append(allowHlsFallback).append('\n');
        if (preferredAudioLanguage != null) {
            sb.append("- preferredAudioLanguage: ").append(preferredAudioLanguage).append('\n');
        }

        sb.append("\nMuxed video streams:");
        appendVideoStreams(sb, streamInfo.getVideoStreams(), false);

        sb.append("\n\nVideo-only streams:");
        appendVideoStreams(sb, streamInfo.getVideoOnlyStreams(), true);

        sb.append("\n\nAudio streams:");
        appendAudioStreams(sb, streamInfo.getAudioStreams());

        String hlsUrl = streamInfo.getHlsUrl();
        sb.append("\n\nHLS manifest: ").append(hlsUrl != null && !hlsUrl.isEmpty() ? "present" : "none");

        StreamSelection selection = select(streamInfo);
        sb.append("\n\nResult: ").append(selection != null ? "a stream is selectable" : "no suitable stream found");
        return sb.toString();
    }

    /**
     * Logs the streams contained in the given {@link StreamInfo} together with the reason each
     * of them is usable or filtered out by this policy.  Intended for diagnosing why
     * {@link #select(StreamInfo)} returns {@code null}; does nothing in release builds.
     */
    public void logStreamInfoDetails(StreamInfo streamInfo) {
        if (!BuildConfig.DEBUG) {
            return;
        }
        List<VideoStream> videoStreams = streamInfo.getVideoStreams();
        List<VideoStream> videoOnlyStreams = streamInfo.getVideoOnlyStreams();
        List<AudioStream> audioStreams = streamInfo.getAudioStreams();
        String hlsUrl = streamInfo.getHlsUrl();
        Logger.d(this, "Policy: %s", this);
        Logger.d(this, "StreamInfo contains: %d muxed video stream(s), %d video-only stream(s), %d audio stream(s), HLS: %s",
                sizeOf(videoStreams), sizeOf(videoOnlyStreams), sizeOf(audioStreams),
                hlsUrl != null && !hlsUrl.isEmpty() ? "present" : "none");
        logVideoStreams("Muxed video", videoStreams, false);
        logVideoStreams("Video-only", videoOnlyStreams, true);
        if (audioStreams == null || audioStreams.isEmpty()) {
            Logger.d(this, "Audio streams: (none)");
        } else {
            for (AudioStream audioStream : audioStreams) {
                String reason = getAudioRejectionReason(audioStream, audioStreams);
                Logger.d(this, "Audio stream %s %s", describeAudioStream(audioStream),
                        reason == null ? "[usable]" : "[filtered: " + reason + "]");
            }
        }
    }

    private void logVideoStreams(String what, List<VideoStream> streams, boolean videoOnly) {
        if (streams == null || streams.isEmpty()) {
            Logger.d(this, "%s streams: (none)", what);
            return;
        }
        for (VideoStream stream : streams) {
            String reason = getVideoRejectionReason(stream, videoOnly);
            Logger.d(this, "%s stream %s %s", what, describeVideoStream(stream),
                    reason == null ? "[usable]" : "[filtered: " + reason + "]");
        }
    }

    private static int sizeOf(List<?> list) {
        return list != null ? list.size() : 0;
    }

    private void appendVideoStreams(StringBuilder sb, List<VideoStream> streams, boolean videoOnly) {
        if (streams == null || streams.isEmpty()) {
            sb.append("\n- (none)");
            return;
        }
        for (VideoStream stream : streams) {
            sb.append("\n- ").append(describeVideoStream(stream));
            String reason = getVideoRejectionReason(stream, videoOnly);
            sb.append(reason == null ? " [usable as video source]" : " [filtered: " + reason + "]");
        }
    }

    private String describeVideoStream(VideoStream stream) {
        if (stream == null) {
            return "null";
        }
        return stream.getResolution()
                + ", format=" + stream.getFormat()
                + ", codec=" + stream.getCodec()
                + ", videoOnly=" + stream.isVideoOnly()
                + ", url=" + stream.isUrl()
                + ", delivery=" + stream.getDeliveryMethod();
    }

    private String getVideoRejectionReason(VideoStream stream, boolean videoOnly) {
        if (stream == null) {
            return "missing stream";
        }
        if (videoOnly && !allowVideoOnly) {
            return "video-only streams are not allowed by this selection";
        }
        if (!stream.isUrl()) {
            return "not a downloadable/playable URL";
        }
        if (!isAllowedVideoFormat(stream.getFormat())) {
            return "format " + stream.getFormat() + " is not allowed";
        }
        int codecMinSdk = videoCodecMinSdk(stream.getCodec());
        if (sdkInt < codecMinSdk) {
            return "codec " + stream.getCodec() + " requires API " + codecMinSdk + " (device is API " + sdkInt + ")";
        }
        VideoResolution resolution = VideoResolution.resolutionToVideoResolution(stream.getResolution());
        if (minResolution != null && minResolution.isBetterQualityThan(resolution)) {
            return "resolution " + resolution.name() + " is below minimum " + minResolution.name();
        }
        if (maxResolution != null && resolution.isBetterQualityThan(maxResolution)) {
            return "resolution " + resolution.name() + " is above maximum " + maxResolution.name();
        }
        return null;
    }

    private void appendAudioStreams(StringBuilder sb, List<AudioStream> audioStreams) {
        if (audioStreams == null || audioStreams.isEmpty()) {
            sb.append("\n- (none)");
            return;
        }
        for (AudioStream audioStream : audioStreams) {
            sb.append("\n- ").append(describeAudioStream(audioStream));
            String reason = getAudioRejectionReason(audioStream, audioStreams);
            sb.append(reason == null ? " [usable]" : " [note: " + reason + "]");
        }
        AudioStream picked = pickAudioFromList(audioStreams);
        sb.append("\n- selected for video-only: ").append(picked != null ? describeAudioStream(picked) : "(none)");
    }

    private String describeAudioStream(AudioStream as) {
        if (as == null) {
            return "null";
        }
        String lang = as.getAudioLocale() != null ? as.getAudioLocale().getLanguage() : null;
        return "bitrate=" + as.getAverageBitrate()
                + ", format=" + as.getFormat()
                + ", codec=" + as.getCodec()
                + ", trackType=" + as.getAudioTrackType()
                + ", locale=" + (lang != null ? lang : "*")
                + ", url=" + as.isUrl()
                + ", delivery=" + as.getDeliveryMethod();
    }

    private String getAudioRejectionReason(AudioStream audioStream, List<AudioStream> audioStreams) {
        if (audioStream == null) {
            return "missing stream";
        }
        if (!audioStream.isUrl()) {
            return "not a downloadable/playable URL";
        }
        if (!isAllowedAudioFormat(audioStream.getFormat())) {
            return "format " + audioStream.getFormat() + " is not allowed";
        }
        int codecMinSdk = audioCodecMinSdk(audioStream.getCodec());
        if (sdkInt < codecMinSdk) {
            return "codec " + audioStream.getCodec() + " requires API " + codecMinSdk + " (device is API " + sdkInt + ")";
        }
        if (preferredAudioLanguage != null) {
            AudioStream preferred = findAudioByLanguage(audioStreams, preferredAudioLanguage);
            if (preferred != null && preferred != audioStream) {
                return "preferred language " + preferredAudioLanguage + " was selected instead";
            }
            if (preferred == null && !isOriginalAudio(audioStream)) {
                return "not original audio and preferred language " + preferredAudioLanguage + " not found";
            }
        } else if (!isOriginalAudio(audioStream)) {
            return "not original audio track";
        }
        return null;
    }

    private AudioStream pickAudioFromList(List<AudioStream> audioStreams) {
        if (audioStreams == null || audioStreams.isEmpty()) {
            return null;
        }
        if (preferredAudioLanguage != null) {
            AudioStream preferred = findAudioByLanguage(audioStreams, preferredAudioLanguage);
            if (preferred != null) {
                return preferred;
            }
        }
        AudioStream best = null;
        for (AudioStream audioStream : audioStreams) {
            if (audioStream != null && audioStream.isUrl() && isAllowedAudioFormat(audioStream.getFormat()) && isOriginalAudio(audioStream) && isAudioCodecSupported(audioStream) && isBetter(best, audioStream)) {
                best = audioStream;
            }
        }
        return best;
    }

    private AudioStream pickAudio(StreamInfo streamInfo) {
        final List<AudioStream> audioStreams = streamInfo.getAudioStreams();
        if (audioStreams == null || audioStreams.isEmpty()) {
            return null;
        }
        if (BuildConfig.DEBUG) {
            for (AudioStream vs : audioStreams) {
                Logger.d(this, "AudioStream %s", toHumanReadable(vs));
            }
        }

        // An explicitly selected language always wins over the "original" stream.
        if (preferredAudioLanguage != null) {
            AudioStream preferred = findAudioByLanguage(audioStreams, preferredAudioLanguage);
            if (preferred != null) {
                if (BuildConfig.DEBUG) {
                    Logger.d(this, "preferred audio %s", toHumanReadable(preferred));
                }
                return preferred;
            }
        }

        AudioStream best = null;
        for (AudioStream audioStream : audioStreams) {
            if (audioStream != null && audioStream.isUrl() && isAllowedAudioFormat(audioStream.getFormat()) && isOriginalAudio(audioStream) && isAudioCodecSupported(audioStream) && isBetter(best, audioStream)) {
                if (BuildConfig.DEBUG) {
                    Logger.d(this, "better %s -> %s", toHumanReadable(best), toHumanReadable(audioStream));
                }
                best = audioStream;
            } else if (BuildConfig.DEBUG) {
                String reason = getAudioRejectionReason(audioStream, audioStreams);
                if (reason != null) {
                    Logger.d(this, "rejected audio %s: %s", toHumanReadable(audioStream), reason);
                }
            }
        }
        if (BuildConfig.DEBUG) {
            Logger.d(this, "best %s", toHumanReadable(best));
        }
        return best;
    }

    /**
     * Finds the best stream matching the given language code.  Only streams this device can
     * decode are considered, so a preferred language never selects an unsupported codec or
     * a disabled format.
     */
    private AudioStream findAudioByLanguage(List<AudioStream> audioStreams, String languageCode) {
        AudioStream bestMatch = null;
        for (AudioStream audioStream : audioStreams) {
            if (audioStream == null || !audioStream.isUrl() || audioStream.getAudioLocale() == null) {
                continue;
            }
            if (!isAllowedAudioFormat(audioStream.getFormat()) || !isAudioCodecSupported(audioStream)) {
                continue;
            }
            String lang = audioStream.getAudioLocale().getLanguage();
            if (lang != null && lang.equalsIgnoreCase(languageCode) && isBetter(bestMatch, audioStream)) {
                bestMatch = audioStream;
            }
        }
        return bestMatch;
    }

    private static String toHumanReadable(AudioStream as) {
        return as != null ? "AudioStream(" + as.getAverageBitrate() + ", " + as.getFormat() + ", codec=" + as.getCodec() + ", q=" + as.getQuality() + ", isUrl=" + as.isUrl() + ",delivery=" + as.getDeliveryMethod() + ",type=" + as.getAudioTrackType() + ",loc=" + as.getAudioLocale() + ")" : "NULL";
    }

    private static boolean isOriginalAudio(AudioStream audioStream) {
        AudioTrackType trackType = audioStream.getAudioTrackType();
        // Accept streams with ORIGINAL type, or with null type (unknown/legacy)
        return trackType == null || trackType == AudioTrackType.ORIGINAL;
    }

    private boolean isBetter(AudioStream best, AudioStream other) {
        if (best == null) {
            return true;
        }
        switch (videoQuality) {
            case LEAST_BANDWIDTH:
                return other.getAverageBitrate() < best.getAverageBitrate();
            case BEST_QUALITY:
                return best.getAverageBitrate() < other.getAverageBitrate();
        }
        throw new IllegalStateException("Unexpected videoQuality:" + videoQuality);
    }

    private static boolean isSecondBetterFormat(VideoStream stream1, VideoStream stream2) {
        final int format1Idx = VIDEO_FORMAT_QUALITY.indexOf(stream1.getFormat());
        final int format2Idx = VIDEO_FORMAT_QUALITY.indexOf(stream2.getFormat());
        if (format2Idx < 0) {
            return false;
        }
        if (format1Idx < 0) {
            return true;
        }
        return (format2Idx < format1Idx);
    }

    private VideoStreamWithResolution pickVideo(StreamInfo streamInfo) {
        List<VideoStream> streams = collectVideoStreams(streamInfo);
        if (BuildConfig.DEBUG) {
            for (VideoStream vs : streams) {
                Logger.d(this, "found %s", VideoStreamWithResolution.toHumanReadable(vs));
            }
            if (streams.isEmpty()) {
                Logger.d(this, "No candidate video streams (allowVideoOnly=%s, muxed=%d, videoOnly=%d)",
                        allowVideoOnly, sizeOf(streamInfo.getVideoStreams()), sizeOf(streamInfo.getVideoOnlyStreams()));
            }
        }
        return pick(streams);
    }

    /**
     * Collects all candidate video streams for the given {@link StreamInfo}.
     */
    private List<VideoStream> collectVideoStreams(StreamInfo streamInfo) {
        if (!allowVideoOnly) {
            return streamInfo.getVideoStreams();
        }
        List<VideoStream> streams = new ArrayList<>(streamInfo.getVideoStreams());
        streams.addAll(streamInfo.getVideoOnlyStreams());
        return streams;
    }

    /**
     * Returns all valid video resolutions offered by the given {@link StreamInfo}.
     * Filters out unsupported formats and returns a
     * deduplicated, highest‑to‑lowest list of {@link VideoResolution}.
     *
     * @param streamInfo the full stream descriptor for the currently loaded video; must not be null
     * @return a sorted list (highest first) of all valid {@link VideoResolution} values offered
     *         by the video; never {@code null}, but may be empty if no playable streams exist
     */
    public List<VideoResolution> getAvailableResolutions(StreamInfo streamInfo) {
        Set<VideoResolution> found = EnumSet.noneOf(VideoResolution.class);
        for (VideoStream stream : collectVideoStreams(streamInfo)) {
            if (isUsable(stream)) {
                VideoResolution resolution = VideoResolution.resolutionToVideoResolution(stream.getResolution());
                if (resolution != VideoResolution.RES_UNKNOWN) {
                    found.add(resolution);
                }
            }
        }
        List<VideoResolution> resolutions = new ArrayList<>(found);
        Collections.sort(resolutions, Collections.reverseOrder()); // highest first
        return resolutions;
    }

    private boolean isUsable(VideoStream stream) {
        return stream.isUrl() && isAllowedVideoFormat(stream.getFormat()) && isVideoCodecSupported(stream);
    }

    private VideoStreamWithResolution pick(Collection<VideoStream> streams) {
        VideoStreamWithResolution best = null;
        for (VideoStream stream : streams) {
            VideoStreamWithResolution videoStream = new VideoStreamWithResolution(stream);
            if (isAllowed(videoStream.resolution) && isAllowedVideoFormat(videoStream.videoStream.getFormat()) && stream.isUrl() && isVideoCodecSupported(stream)) {
                switch (videoQuality) {
                    case BEST_QUALITY:
                        if (videoStream.isBetterQualityThan(best)) {
                            if (BuildConfig.DEBUG) {
                                Logger.d(this, "better quality %s -> %s", VideoStreamWithResolution.toHumanReadable(best), VideoStreamWithResolution.toHumanReadable(videoStream));
                            }
                            best = videoStream;
                        }
                        break;
                    case LEAST_BANDWIDTH:
                        if (videoStream.isLessNetworkUsageThan(best)) {
                            if (BuildConfig.DEBUG) {
                                Logger.d(this, "less network %s -> %s", VideoStreamWithResolution.toHumanReadable(best), VideoStreamWithResolution.toHumanReadable(videoStream));
                            }
                            best = videoStream;
                        }
                        break;
                }
            } else if (BuildConfig.DEBUG) {
                Logger.d(this, "rejected %s: %s", VideoStreamWithResolution.toHumanReadable(videoStream), getVideoRejectionReason(stream, false));
            }
        }
        if (BuildConfig.DEBUG) {
            Logger.d(this, "best -> %s", VideoStreamWithResolution.toHumanReadable(best));
        }
        return best;
    }

    private boolean isAllowed(VideoResolution resolution) {
        if (minResolution != null && minResolution.isBetterQualityThan(resolution)) {
            return false;
        }

        if (maxResolution != null && resolution.isBetterQualityThan(maxResolution)) {
            return false;
        }

        return true;
    }

    private boolean isAllowedVideoFormat(MediaFormat format) {
        return allowedFormats.contains(format);
    }

    private boolean isAllowedAudioFormat(MediaFormat format) {
        return allowedFormats.contains(format);
    }

    // Minimum API levels for platform decoders; the app bundles no software codec extensions.
    private static final int MIN_SDK_VP9 = 21;   // Android 5.0
    private static final int MIN_SDK_OPUS = 21;  // Android 5.0
    private static final int MIN_SDK_AV1 = 29;   // Android 10
    private static final int MIN_SDK_HE_AAC = 16;   // Android 4.1 (mp4a.40.5 / mp4a.40.29)
    private static final int MIN_SDK_XHE_AAC = 28;  // Android 9 (mp4a.40.42, USAC)

    /**
     * Returns the minimum API level needed to decode the given video codec, or 0 if the codec
     * is supported on every API level (or unknown, in which case the stream is kept).
     */
    private static int videoCodecMinSdk(String codec) {
        if (codec == null) {
            return 0;
        }
        if (codec.startsWith("av01")) {
            return MIN_SDK_AV1;
        }
        if (codec.startsWith("vp9") || codec.startsWith("vp09")) {
            return MIN_SDK_VP9;
        }
        return 0;
    }

    /**
     * Returns the minimum API level needed to decode the given audio codec, or 0 if the codec
     * is supported on every API level (or unknown, in which case the stream is kept).
     */
    private static int audioCodecMinSdk(String codec) {
        if (codec == null) {
            return 0;
        }
        if (codec.startsWith("opus")) {
            return MIN_SDK_OPUS;
        }
        if (codec.startsWith("mp4a.40.42")) {
            return MIN_SDK_XHE_AAC;
        }
        if (codec.startsWith("mp4a.40.29") || codec.startsWith("mp4a.40.5")) {
            return MIN_SDK_HE_AAC;
        }
        return 0;
    }

    private boolean isVideoCodecSupported(VideoStream stream) {
        return sdkInt >= videoCodecMinSdk(stream.getCodec());
    }

    private boolean isAudioCodecSupported(AudioStream stream) {
        return sdkInt >= audioCodecMinSdk(stream.getCodec());
    }

    private static class VideoStreamWithResolution {
        final VideoStream videoStream;
        final VideoResolution resolution;

        VideoStreamWithResolution(VideoStream videoStream) {
            this.videoStream = videoStream;
            this.resolution = VideoResolution.resolutionToVideoResolution(videoStream.getResolution());
        }

        boolean isBetterQualityThan(VideoStreamWithResolution other) {
            return other == null || resolution.isBetterQualityThan(other.resolution) || (resolution == other.resolution && isSecondBetterFormat(other.videoStream, videoStream));
        }

        boolean isLessNetworkUsageThan(VideoStreamWithResolution other) {
            return other == null || resolution.isLessNetworkUsageThan(other.resolution) || (resolution == other.resolution && isSecondBetterFormat(other.videoStream, videoStream));
        }

        private String toHumanReadable() {
            return "VideoStream(" + resolution.name() +
                    ", format=" + videoStream.getFormat() +
                    ", codec=" + videoStream.getCodec() +
                    ", quality=" + videoStream.getQuality() +
                    ",videoOnly=" + videoStream.isVideoOnly() +
                    ",isUrl=" + videoStream.isUrl() +
                    ",delivery=" + videoStream.getDeliveryMethod() + ")";
        }

        private static String toHumanReadable(VideoStreamWithResolution v) {
            return v != null ? v.toHumanReadable() : "NULL";
        }

        private static String toHumanReadable(VideoStream v) {
            return v != null ? new VideoStreamWithResolution(v).toHumanReadable() : "NULL";
        }
    }

    public static class StreamSelection {
        /** The selected video stream, or {@code null} when {@link #isHls()} is true. */
        final VideoStream videoStream;
        final VideoResolution resolution;
        final AudioStream audioStream;
        /** The HLS manifest URL, or {@code null} when a progressive/adaptive stream was selected. */
        final String hlsUrl;

        StreamSelection(VideoStream videoStream, VideoResolution resolution, AudioStream audioStream) {
            this(videoStream, resolution, audioStream, null);
        }

        private StreamSelection(VideoStream videoStream, VideoResolution resolution,
                                AudioStream audioStream, String hlsUrl) {
            this.videoStream = videoStream;
            this.resolution = resolution;
            this.audioStream = audioStream;
            this.hlsUrl = hlsUrl;
        }

        /**
         * Creates a selection backed by the HLS manifest of the video. An HLS stream contains
         * both the video and the audio tracks, so there is no separate video/audio stream.
         *
         * @param hlsUrl the HLS manifest URL
         * @return the HLS based selection
         */
        static StreamSelection forHls(String hlsUrl) {
            return new StreamSelection(null, VideoResolution.RES_UNKNOWN, null, hlsUrl);
        }

        public VideoStream getVideoStream() {
            return videoStream;
        }

        /**
         * @return true if this selection should be played from the HLS manifest
         */
        public boolean isHls() {
            return hlsUrl != null;
        }

        /**
         * @return the HLS manifest URL if this is an HLS selection, null otherwise
         */
        public String getHlsUrl() {
            return hlsUrl;
        }

        /**
         * Returns the URI to play: the HLS manifest for HLS selections, otherwise the URL of the
         * selected video stream.
         */
        public Uri getVideoStreamUri() {
            if (isHls()) {
                return Uri.parse(hlsUrl);
            }
            return videoStream != null && videoStream.isUrl() ? Uri.parse(videoStream.getContent()) : null;
        }

        public Uri getAudioStreamUri() {
            return audioStream != null && audioStream.isUrl() ? Uri.parse(audioStream.getContent()) : null;
        }

        public VideoResolution getResolution() {
            return resolution;
        }

        public AudioStream getAudioStream() {
            return audioStream;
        }
    }
}
