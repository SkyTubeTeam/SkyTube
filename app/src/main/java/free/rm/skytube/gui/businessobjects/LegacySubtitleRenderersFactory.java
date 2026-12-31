package free.rm.skytube.gui.businessobjects;

import android.content.Context;
import android.os.Looper;

import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.exoplayer.text.TextRenderer;

import java.util.ArrayList;

/**
 * A {@link DefaultRenderersFactory} that enables legacy subtitle decoding.
 *
 * <p>SkyTube adds side-loaded subtitles (e.g. YouTube TTML) through {@code SingleSampleMediaSource},
 * which is only compatible with legacy subtitle decoding. Media3 disables legacy decoding by
 * default, so without this network playback fails with "Legacy decoding is disabled, can't handle
 * application/ttml+xml samples" while downloaded files (which carry no subtitle track) still play.
 *
 * <p>Both {@code SingleSampleMediaSource} and legacy decoding are deprecated in Media3 and may be
 * removed in a future release; moving subtitles to the cues-based extraction pipeline would remove
 * the need for this class.
 */
public class LegacySubtitleRenderersFactory extends DefaultRenderersFactory {

    public LegacySubtitleRenderersFactory(Context context) {
        super(context);
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void buildTextRenderers(Context context, TextOutput output, Looper outputLooper,
            @ExtensionRendererMode int extensionRendererMode, ArrayList<Renderer> out) {
        TextRenderer textRenderer = new TextRenderer(output, outputLooper);
        textRenderer.experimentalSetLegacyDecodingEnabled(true);
        out.add(textRenderer);
    }
}
