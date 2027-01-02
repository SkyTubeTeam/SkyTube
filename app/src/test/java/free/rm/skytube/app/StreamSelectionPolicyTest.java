package free.rm.skytube.app;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.services.youtube.ItagItem;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.AudioTrackType;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import free.rm.skytube.businessobjects.YouTube.VideoStream.VideoQuality;
import free.rm.skytube.businessobjects.YouTube.VideoStream.VideoResolution;

public class StreamSelectionPolicyTest {

    private static final String HLS_URL = "https://example.com/manifest.m3u8";

    @Test
    void testBestVideoQualitySelection() {
        StreamSelectionPolicy policy = new StreamSelectionPolicy(false, VideoResolution.RES_1080P, VideoResolution.RES_480P, VideoQuality.BEST_QUALITY);
        test(policy, "1080P", "480P", "720P", "1080P", "1440P");
        test(policy, "1080P", "480P", "720P", "1080P");
        test(policy, "720P", "480P", "720P");
        test(policy, null, "144P", "1440P");
    }

    @Test
    void testLeastNetworkUsageSelection() {
        StreamSelectionPolicy policy = new StreamSelectionPolicy(false, VideoResolution.RES_1080P, VideoResolution.RES_480P, VideoQuality.LEAST_BANDWIDTH);
        test(policy, "480P", "144P", "480P", "720P", "1080P", "1440P");
        test(policy, "480P", "480P", "720P", "1080P");
        test(policy, "720P", "720P", "1080P");
        test(policy, null, "144P", "1440P");
    }

    @Test
    void testBetterFormatSelection() {
        StreamSelectionPolicy policy = new StreamSelectionPolicy(false, VideoResolution.RES_1080P, VideoResolution.RES_480P, VideoQuality.BEST_QUALITY);

        test(policy, MediaFormat.MPEG_4, MediaFormat.v3GPP, MediaFormat.MPEG_4);
        test(policy, MediaFormat.WEBM, MediaFormat.v3GPP, MediaFormat.WEBM, MediaFormat.MPEG_4);
        test(policy, MediaFormat.MPEG_4, MediaFormat.VTT, MediaFormat.MPEG_4);
    }

    @Test
    void testBetterFormatSelectionForLeastBandwith() {
        StreamSelectionPolicy policy = new StreamSelectionPolicy(false, VideoResolution.RES_1080P, VideoResolution.RES_480P, VideoQuality.LEAST_BANDWIDTH);

        test(policy, MediaFormat.MPEG_4, MediaFormat.v3GPP, MediaFormat.MPEG_4);
        test(policy, MediaFormat.WEBM, MediaFormat.v3GPP, MediaFormat.WEBM, MediaFormat.MPEG_4);
        test(policy, MediaFormat.MPEG_4, MediaFormat.VTT, MediaFormat.MPEG_4);
    }

    @Test
    void testGetAvailableResolutionsOfEmptyStreamInfo() {
        StreamSelectionPolicy policy = policy(false);

        Assertions.assertTrue(policy.getAvailableResolutions(streamInfo()).isEmpty());
    }

    @Test
    void testGetAvailableResolutionsAreDeduplicatedAndSortedHighestFirst() {
        StreamSelectionPolicy policy = policy(false);
        StreamInfo streamInfo = streamInfo(
                videoStream("720P", MediaFormat.WEBM, true),
                videoStream("1080P", MediaFormat.WEBM, true),
                videoStream("480P", MediaFormat.WEBM, true),
                videoStream("720P", MediaFormat.MPEG_4, true));

        Assertions.assertEquals(
                Arrays.asList(VideoResolution.RES_1080P, VideoResolution.RES_720P, VideoResolution.RES_480P),
                policy.getAvailableResolutions(streamInfo));
    }

    @Test
    void testGetAvailableResolutionsSkipsUnsupportedFormats() {
        StreamSelectionPolicy policy = policy(false);
        StreamInfo streamInfo = streamInfo(
                videoStream("1080P", MediaFormat.WEBM, true),
                videoStream("720P", MediaFormat.VTT, true));

        Assertions.assertEquals(
                Collections.singletonList(VideoResolution.RES_1080P),
                policy.getAvailableResolutions(streamInfo));
    }

    @Test
    void testGetAvailableResolutionsSkipsNonUrlAndUnknownResolutions() {
        StreamSelectionPolicy policy = policy(false);
        StreamInfo streamInfo = streamInfo(
                videoStream("1080P", MediaFormat.WEBM, true),
                videoStream("720P", MediaFormat.WEBM, false),
                videoStream("999P", MediaFormat.WEBM, true));

        Assertions.assertEquals(
                Collections.singletonList(VideoResolution.RES_1080P),
                policy.getAvailableResolutions(streamInfo));
    }

    @Test
    void testGetAvailableResolutionsExcludesVideoOnlyWhenNotAllowed() {
        StreamSelectionPolicy policy = policy(false);
        StreamInfo streamInfo = streamInfo(
                Collections.singletonList(videoStream("1080P", MediaFormat.WEBM, true)),
                Collections.singletonList(videoStream("2160P", MediaFormat.WEBM, true, true)));

        Assertions.assertEquals(
                Collections.singletonList(VideoResolution.RES_1080P),
                policy.getAvailableResolutions(streamInfo));
    }

    @Test
    void testGetAvailableResolutionsIncludesVideoOnlyWhenAllowed() {
        StreamSelectionPolicy policy = policy(true);
        StreamInfo streamInfo = streamInfo(
                Collections.singletonList(videoStream("1080P", MediaFormat.WEBM, true)),
                Collections.singletonList(videoStream("2160P", MediaFormat.WEBM, true, true)));

        Assertions.assertEquals(
                Arrays.asList(VideoResolution.RES_2160P, VideoResolution.RES_1080P),
                policy.getAvailableResolutions(streamInfo));
    }

    // ---- Codec / format filtering tests (from cherry-picked commit) ----

    @Test
    void testVp9VideoFilteredBelowApi21() {
        StreamInfo streamInfo = streamInfo(videoStreamWithCodec("144P", MediaFormat.WEBM, "vp9", false));

        Assertions.assertNull(policyOnApi(16, false).select(streamInfo));
        Assertions.assertNotNull(policyOnApi(21, false).select(streamInfo));
    }

    @Test
    void testAv1VideoFilteredBelowApi29() {
        StreamInfo streamInfo = streamInfo(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "av01.0.08M.08", false));

        Assertions.assertNull(policyOnApi(21, false).select(streamInfo));
        Assertions.assertNotNull(policyOnApi(29, false).select(streamInfo));
    }

    @Test
    void testOldApiSelectsDecodableStreamAmongNewerCodecs() {
        StreamInfo streamInfo = streamInfo(Arrays.asList(
                videoStreamWithCodec("144P", MediaFormat.WEBM, "vp9", false),
                videoStreamWithCodec("144P", MediaFormat.MPEG_4, "av01.0.08M.08", false),
                videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", false)),
                Collections.emptyList());

        StreamSelectionPolicy.StreamSelection selection = policyOnApi(16, false).select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertEquals("avc1.4D400C", selection.getVideoStream().getCodec());
    }

    @Test
    void testOpusAudioFilteredBelowApi21() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(
                audioStreamWithCodec("opus", MediaFormat.WEBMA_OPUS, 50),
                audioStreamWithCodec("mp4a.40.2", MediaFormat.M4A, 128)));

        StreamSelectionPolicy.StreamSelection oldDevice = policyOnApi(16, true).select(streamInfo);
        Assertions.assertNotNull(oldDevice);
        Assertions.assertEquals("mp4a.40.2", oldDevice.getAudioStream().getCodec());

        StreamSelectionPolicy.StreamSelection newDevice = policyOnApi(21, true).select(streamInfo);
        Assertions.assertNotNull(newDevice);
        Assertions.assertEquals("opus", newDevice.getAudioStream().getCodec());
    }

    @Test
    void testHeAacFilteredBelowApi16() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(
                audioStreamWithCodec("mp4a.40.5", MediaFormat.M4A, 48),
                audioStreamWithCodec("mp4a.40.2", MediaFormat.M4A, 128)));

        StreamSelectionPolicy.StreamSelection oldDevice = policyOnApi(15, true).select(streamInfo);
        Assertions.assertNotNull(oldDevice);
        Assertions.assertEquals("mp4a.40.2", oldDevice.getAudioStream().getCodec());

        StreamSelectionPolicy.StreamSelection newDevice = policyOnApi(16, true).select(streamInfo);
        Assertions.assertNotNull(newDevice);
        Assertions.assertEquals("mp4a.40.5", newDevice.getAudioStream().getCodec());
    }

    @Test
    void testXheAacFilteredBelowApi28() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(
                audioStreamWithCodec("mp4a.40.42", MediaFormat.M4A, 96),
                audioStreamWithCodec("mp4a.40.2", MediaFormat.M4A, 128)));

        StreamSelectionPolicy.StreamSelection oldDevice = policyOnApi(27, true).select(streamInfo);
        Assertions.assertNotNull(oldDevice);
        Assertions.assertEquals("mp4a.40.2", oldDevice.getAudioStream().getCodec());

        StreamSelectionPolicy.StreamSelection newDevice = policyOnApi(28, true).select(streamInfo);
        Assertions.assertNotNull(newDevice);
        Assertions.assertEquals("mp4a.40.42", newDevice.getAudioStream().getCodec());
    }

    @Test
    void testAvailableResolutionsExcludeUnsupportedCodecs() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Arrays.asList(
                        videoStreamWithCodec("1080P", MediaFormat.WEBM, "vp9", true),
                        videoStreamWithCodec("720P", MediaFormat.MPEG_4, "avc1.4D4020", true)));

        Assertions.assertEquals(
                Collections.singletonList(VideoResolution.RES_720P),
                policyOnApi(16, true).getAvailableResolutions(streamInfo));
    }

    @Test
    void testDefaultConstructorSupportsAllCodecs() {
        StreamSelectionPolicy policy = new StreamSelectionPolicy(true, VideoResolution.RES_UNKNOWN, VideoResolution.RES_UNKNOWN, VideoQuality.LEAST_BANDWIDTH);

        Assertions.assertNotNull(policy.select(streamInfo(videoStreamWithCodec("144P", MediaFormat.WEBM, "vp9", false))));

        StreamInfo videoOnlyInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        videoOnlyInfo.setAudioStreams(Collections.singletonList(audioStreamWithCodec("opus", MediaFormat.WEBMA_OPUS, 50)));
        StreamSelectionPolicy.StreamSelection selection = policy.select(videoOnlyInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertEquals("opus", selection.getAudioStream().getCodec());
    }

    @Test
    void testPreferredAudioLanguageIsPickedForVideoOnlyStream() {
        AudioStream originalEnglish = audioStreamWithLanguage("original", Locale.ENGLISH, 128,
                AudioTrackType.ORIGINAL, "mp4a.40.2", MediaFormat.M4A);
        AudioStream dubbedGerman = audioStreamWithLanguage("german", Locale.GERMAN, 64,
                AudioTrackType.DUBBED, "mp4a.40.2", MediaFormat.M4A);
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(originalEnglish, dubbedGerman));

        StreamSelectionPolicy.StreamSelection preferred =
                policyOnApi(16, true).withLanguage("de").select(streamInfo);
        Assertions.assertNotNull(preferred);
        Assertions.assertEquals("url/german", preferred.getAudioStream().getContent(),
                "The preferred language should be played instead of the original track");

        StreamSelectionPolicy.StreamSelection fallback = policyOnApi(16, true).select(streamInfo);
        Assertions.assertNotNull(fallback);
        Assertions.assertEquals("url/original", fallback.getAudioStream().getContent(),
                "Without a preference the original audio should be used");
    }

    @Test
    void testPreferredAudioLanguageStillRespectsCodecSupport() {
        AudioStream originalEnglish = audioStreamWithLanguage("original", Locale.ENGLISH, 128,
                AudioTrackType.ORIGINAL, "mp4a.40.2", MediaFormat.M4A);
        AudioStream dubbedGermanOpus = audioStreamWithLanguage("german", Locale.GERMAN, 64,
                AudioTrackType.DUBBED, "opus", MediaFormat.WEBMA_OPUS);
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(originalEnglish, dubbedGermanOpus));

        StreamSelectionPolicy.StreamSelection oldDevice =
                policyOnApi(16, true).withLanguage("de").select(streamInfo);
        Assertions.assertNotNull(oldDevice);
        Assertions.assertEquals("url/original", oldDevice.getAudioStream().getContent(),
                "The preferred language must not select a codec the device cannot decode");

        StreamSelectionPolicy.StreamSelection newDevice =
                policyOnApi(21, true).withLanguage("de").select(streamInfo);
        Assertions.assertNotNull(newDevice);
        Assertions.assertEquals("url/german", newDevice.getAudioStream().getContent());
    }

    @Test
    void testVideoFormatGating() {
        StreamInfo streamInfo = streamInfo(
                videoStream("144P", MediaFormat.WEBM, true),
                videoStream("144P", MediaFormat.MPEG_4, true));

        StreamSelectionPolicy.StreamSelection mpeg4Only = policyWithFormats(EnumSet.of(MediaFormat.MPEG_4)).select(streamInfo);
        Assertions.assertNotNull(mpeg4Only);
        Assertions.assertEquals(MediaFormat.MPEG_4, mpeg4Only.getVideoStream().getFormat());

        StreamSelectionPolicy.StreamSelection webmOnly = policyWithFormats(EnumSet.of(MediaFormat.WEBM)).select(streamInfo);
        Assertions.assertNotNull(webmOnly);
        Assertions.assertEquals(MediaFormat.WEBM, webmOnly.getVideoStream().getFormat());

        Assertions.assertNull(policyWithFormats(EnumSet.noneOf(MediaFormat.class)).select(streamInfo));
    }

    @Test
    void testAudioFormatGating() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStreamWithCodec("144P", MediaFormat.MPEG_4, "avc1.4D400C", true)));
        streamInfo.setAudioStreams(Arrays.asList(
                audioStreamWithCodec("opus", MediaFormat.WEBMA_OPUS, 50),
                audioStreamWithCodec("mp4a.40.2", MediaFormat.M4A, 128)));

        StreamSelectionPolicy.StreamSelection m4aOnly = policyWithFormats(EnumSet.of(MediaFormat.MPEG_4, MediaFormat.M4A)).select(streamInfo);
        Assertions.assertNotNull(m4aOnly);
        Assertions.assertEquals(MediaFormat.M4A, m4aOnly.getAudioStream().getFormat());

        StreamSelectionPolicy.StreamSelection opusOnly = policyWithFormats(EnumSet.of(MediaFormat.MPEG_4, MediaFormat.WEBMA_OPUS)).select(streamInfo);
        Assertions.assertNotNull(opusOnly);
        Assertions.assertEquals(MediaFormat.WEBMA_OPUS, opusOnly.getAudioStream().getFormat());

        // a video-only stream without any allowed audio format cannot be played
        Assertions.assertNull(policyWithFormats(EnumSet.of(MediaFormat.MPEG_4)).select(streamInfo));
    }

    // ---- HLS fallback tests (from HEAD) ----

    @Test
    void testHlsFallbackIsUsedWhenNoStreamsAreAvailable() {
        StreamInfo streamInfo = streamInfo();
        streamInfo.setHlsUrl(HLS_URL);

        Assertions.assertNull(policy(true).select(streamInfo),
                "Without the HLS fallback nothing should be selected");

        StreamSelectionPolicy.StreamSelection selection =
                policy(true).withHlsFallback(true).select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertTrue(selection.isHls());
        Assertions.assertEquals(HLS_URL, selection.getHlsUrl());
        Assertions.assertNull(selection.getVideoStream());
        Assertions.assertNull(selection.getAudioStream());
    }

    @Test
    void testHlsFallbackIsUsedWhenOnlyVideoOnlyStreamsAreAvailable() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStream("1080P", MediaFormat.WEBM, true, true)));
        streamInfo.setHlsUrl(HLS_URL);

        Assertions.assertNull(policy(false).select(streamInfo),
                "Video-only streams are not allowed by the policy");

        StreamSelectionPolicy.StreamSelection selection =
                policy(false).withHlsFallback(true).select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertTrue(selection.isHls());
    }

    @Test
    void testHlsFallbackIsUsedWhenVideoOnlyStreamHasNoAudio() {
        StreamInfo streamInfo = streamInfo(
                Collections.emptyList(),
                Collections.singletonList(videoStream("1080P", MediaFormat.WEBM, true, true)));
        streamInfo.setHlsUrl(HLS_URL);

        Assertions.assertNull(policy(true).select(streamInfo),
                "A video-only stream without audio is not playable");

        StreamSelectionPolicy.StreamSelection selection =
                policy(true).withHlsFallback(true).select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertTrue(selection.isHls());
    }

    @Test
    void testStreamsArePreferredOverHls() {
        StreamInfo streamInfo = streamInfo(videoStream("720P", MediaFormat.MPEG_4, true));
        streamInfo.setHlsUrl(HLS_URL);

        StreamSelectionPolicy.StreamSelection selection =
                policy(false).withHlsFallback(true).select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertFalse(selection.isHls());
        Assertions.assertEquals("720P", selection.getVideoStream().resolution);
    }

    @Test
    void testNoHlsSelectionWhenThereIsNoManifest() {
        StreamInfo streamInfo = streamInfo();

        Assertions.assertNull(policy(true).withHlsFallback(true).select(streamInfo));
    }

    @Test
    void testHlsFallbackIsPreservedByPolicyCopies() {
        StreamInfo streamInfo = streamInfo();
        streamInfo.setHlsUrl(HLS_URL);

        StreamSelectionPolicy.StreamSelection selection = policy(true)
                .withAllowVideoOnly(false)
                .withResolution(VideoResolution.RES_720P)
                .withHlsFallback(true)
                .select(streamInfo);
        Assertions.assertNotNull(selection);
        Assertions.assertTrue(selection.isHls());
    }

    // ---- Helper methods ----

    private static StreamSelectionPolicy policyOnApi(int sdkInt, boolean allowVideoOnly) {
        return new StreamSelectionPolicy(allowVideoOnly, VideoResolution.RES_UNKNOWN, VideoResolution.RES_UNKNOWN, VideoQuality.LEAST_BANDWIDTH, sdkInt);
    }

    private static StreamSelectionPolicy policyWithFormats(Set<MediaFormat> formats) {
        return new StreamSelectionPolicy(true, VideoResolution.RES_UNKNOWN, VideoResolution.RES_UNKNOWN, VideoQuality.LEAST_BANDWIDTH, Integer.MAX_VALUE, formats);
    }

    private static VideoStream videoStreamWithCodec(String resolution, MediaFormat format, String codec, boolean videoOnly) {
        ItagItem itagItem = new ItagItem(1, videoOnly ? ItagItem.ItagType.VIDEO_ONLY : ItagItem.ItagType.VIDEO, format, resolution);
        itagItem.setCodec(codec);
        return new VideoStream.Builder()
                .setId("id-" + resolution + "-" + format + "-" + codec)
                .setContent("url/" + resolution + "-" + codec, true)
                .setMediaFormat(format)
                .setResolution(resolution)
                .setDeliveryMethod(DeliveryMethod.DASH)
                .setIsVideoOnly(videoOnly)
                .setItagItem(itagItem)
                .build();
    }

    private static AudioStream audioStreamWithCodec(String codec, MediaFormat format, int bitrate) {
        ItagItem itagItem = new ItagItem(2, ItagItem.ItagType.AUDIO, format, bitrate);
        itagItem.setCodec(codec);
        return new AudioStream.Builder()
                .setId("audio-" + codec)
                .setContent("url/audio-" + codec, true)
                .setMediaFormat(format)
                .setAverageBitrate(bitrate)
                .setDeliveryMethod(DeliveryMethod.DASH)
                .setItagItem(itagItem)
                .build();
    }

    private static AudioStream audioStreamWithLanguage(String id, Locale locale, int bitrate,
                                                       AudioTrackType trackType, String codec, MediaFormat format) {
        ItagItem itagItem = new ItagItem(2, ItagItem.ItagType.AUDIO, format, bitrate);
        itagItem.setCodec(codec);
        return new AudioStream.Builder()
                .setId("audio-" + id)
                .setContent("url/" + id, true)
                .setMediaFormat(format)
                .setAverageBitrate(bitrate)
                .setDeliveryMethod(DeliveryMethod.DASH)
                .setAudioTrackType(trackType)
                .setAudioLocale(locale)
                .setItagItem(itagItem)
                .build();
    }

    private void test(StreamSelectionPolicy policy, String expectedResolution, String... resolutions) {
        StreamInfo streamInfo = createStreams(resolutions);
        StreamSelectionPolicy.StreamSelection selection = policy.select(streamInfo);
        if (expectedResolution != null) {
            Assertions.assertEquals(expectedResolution, selection.getVideoStream().resolution, "Expecting " + policy + ", available resolutions: " + Arrays.asList(resolutions));
        } else {
            Assertions.assertNull(selection, "Nothing should match");
        }
    }

    private void test(StreamSelectionPolicy policy, MediaFormat expectedFormat, MediaFormat... mediaFormats) {
        StreamInfo streamInfo = createStreams(mediaFormats);
        StreamSelectionPolicy.StreamSelection selection = policy.select(streamInfo);
        if (expectedFormat != null) {
            Assertions.assertEquals(expectedFormat, selection.getVideoStream().getFormat(), "Expecting " + policy + ", available formats: " + Arrays.asList(mediaFormats));
        } else {
            Assertions.assertNull(selection, "Nothing should match");
        }
    }

    private StreamInfo createStreams(MediaFormat... mediaFormats) {
        List<VideoStream> streams = new ArrayList<>();
        for (MediaFormat mediaFormat : mediaFormats) {
            streams.add(
                new VideoStream.Builder()
                    .setId("id-"+mediaFormat.hashCode())
                        .setContent("url/" + mediaFormat, true)
                        .setMediaFormat(mediaFormat)
                        .setResolution("1080P")
                        .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                        .setIsVideoOnly(false)
                        .build());
        }
        return createStreams(streams);
    }

    private StreamInfo createStreams(String... resolutions) {
        List<VideoStream> streams = new ArrayList<>();
        for (String resolution : resolutions) {
            streams.add(
                new VideoStream.Builder()
                    .setId("id-"+resolution.hashCode())
                    .setContent("url/" + resolution, true)
                    .setMediaFormat(MediaFormat.WEBM)
                    .setResolution(resolution)
                    .setIsVideoOnly(false)
                    .setDeliveryMethod(DeliveryMethod.DASH)
                    .build());
        }
        return createStreams(streams);
    }

    private StreamInfo createStreams(List<VideoStream> streams) {
        StreamInfo si = createStreamInfo();
        si.setVideoStreams(streams);
        return si;
    }

    private StreamInfo createStreamInfo() {
        return new StreamInfo(0, "url", "originalUrl", StreamType.VIDEO_STREAM, "id", "name", -1);
    }

    private static StreamSelectionPolicy policy(boolean allowVideoOnly) {
        return new StreamSelectionPolicy(allowVideoOnly, VideoResolution.RES_UNKNOWN, VideoResolution.RES_UNKNOWN, VideoQuality.BEST_QUALITY);
    }

    private StreamInfo streamInfo(VideoStream... videoStreams) {
        return streamInfo(Arrays.asList(videoStreams), Collections.emptyList());
    }

    private StreamInfo streamInfo(List<VideoStream> videoStreams, List<VideoStream> videoOnlyStreams) {
        StreamInfo streamInfo = createStreamInfo();
        streamInfo.setVideoStreams(videoStreams);
        streamInfo.setVideoOnlyStreams(videoOnlyStreams);
        return streamInfo;
    }

    private static VideoStream videoStream(String resolution, MediaFormat format, boolean isUrl) {
        return videoStream(resolution, format, isUrl, false);
    }

    private static VideoStream videoStream(String resolution, MediaFormat format, boolean isUrl, boolean videoOnly) {
        return new VideoStream.Builder()
                .setId("id-" + resolution + "-" + format + "-" + isUrl + "-" + videoOnly)
                .setContent("url/" + resolution, isUrl)
                .setMediaFormat(format)
                .setResolution(resolution)
                .setDeliveryMethod(DeliveryMethod.DASH)
                .setIsVideoOnly(videoOnly)
                .build();
    }
}
