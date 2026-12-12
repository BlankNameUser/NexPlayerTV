package neel.nex.player;

import android.media.AudioFormat;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;

import org.videolan.libvlc.interfaces.IMedia;

import java.util.ArrayList;
import java.util.Locale;

/** TV audio quality badges: real stream values only, adapted from
 *  the phone quality probe. Unknown values are omitted, never
 *  guessed; lossy bit depth is never shown. */
final class TvAudioQuality {
    static final class Quality {
        String format;
        boolean lossless;
        int bitDepth;
        int sampleRate;
        int bitrateBps;
        int channels;
    }

    private TvAudioQuality() {}

    static boolean merge(Quality into, Quality q) {
        if (q == null) return false;
        boolean changed = false;
        if (into.format == null && q.format != null) {
            into.format = q.format;
            into.lossless = q.lossless;
            changed = true;
        }
        if (into.bitDepth == 0 && q.bitDepth > 0) {
            into.bitDepth = q.bitDepth; changed = true;
        }
        if (into.sampleRate == 0 && q.sampleRate > 0) {
            into.sampleRate = q.sampleRate; changed = true;
        }
        if (into.bitrateBps == 0 && q.bitrateBps > 0) {
            into.bitrateBps = q.bitrateBps; changed = true;
        }
        if (into.channels == 0 && q.channels > 0) {
            into.channels = q.channels; changed = true;
        }
        if (!into.lossless && into.bitDepth != 0) {
            into.bitDepth = 0; changed = true;
        }
        // Exact PCM bitrate (rate x depth x channels) when the
        // container reported none — arithmetic on real values,
        // not an estimate. Compressed lossless (FLAC etc.) never
        // gets this: its bitrate is not derivable that way.
        if (into.bitrateBps == 0 && into.bitDepth > 0
                && into.sampleRate > 0 && into.channels > 0
                && ("WAV".equals(into.format) || "AIFF".equals(into.format)
                        || "PCM".equals(into.format))) {
            into.bitrateBps = into.sampleRate * into.bitDepth * into.channels;
            changed = true;
        }
        return changed;
    }

    static IMedia.Track[] tracksOf(IMedia media) {
        if (media == null) return null;
        int count;
        try { count = media.getTrackCount(); } catch (Exception e) { return null; }
        if (count <= 0) return null;
        IMedia.Track[] tracks = new IMedia.Track[count];
        for (int i = 0; i < count; i++) {
            try { tracks[i] = media.getTrack(i); } catch (Exception ignored) {}
        }
        return tracks;
    }

    static void fromVlcTracks(IMedia.Track[] tracks, int preferredId,
                                      String ext, Quality q) {
        if (tracks == null) return;
        IMedia.Track pick = null;
        for (IMedia.Track t : tracks) {
            if (t == null || t.type != IMedia.Track.Type.Audio) continue;
            if (pick == null) pick = t;
            if (preferredId >= 0 && t.id == preferredId) { pick = t; break; }
        }
        if (pick == null) return;
        normalizeFormat(pick.codec, null, ext, q);
        if (pick instanceof IMedia.AudioTrack) {
            IMedia.AudioTrack a = (IMedia.AudioTrack) pick;
            if (a.rate >= 4000 && a.rate <= 768000) q.sampleRate = a.rate;
            if (a.channels > 0 && a.channels <= 32) q.channels = a.channels;
        }
        int br = pick.bitrate; // libVLC reports bits/second
        if (br >= 1000 && br <= 100_000_000) q.bitrateBps = br;
        else if (br >= 8 && br < 1000) q.bitrateBps = br * 1000; // kbps-reporting demuxer
    }

    /** Local file / file:// / content:// only. Never called with
     *  an SMB or network URI (no credentials to leak, no auth the
     *  extractor could not do anyway). */
    static void probeLocal(android.content.Context ctx, String uri, Quality q) {
        if (uri == null || uri.contains("://")
                && !uri.startsWith("file://") && !uri.startsWith("content://")) {
            return;
        }
        Uri u = uri.contains("://") ? Uri.parse(uri) : Uri.fromFile(new java.io.File(uri));
        boolean content = "content".equals(u.getScheme());
        String path = content ? null : u.getPath();
        if (!content && (path == null || path.isEmpty())) return;

        MediaExtractor extractor = null;
        try {
            extractor = new MediaExtractor();
            if (content) extractor.setDataSource(ctx, u, null);
            else extractor.setDataSource(path);
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("audio/")) continue;
                normalizeFormat(null, mime, extensionOf(uri), q);
                if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    int rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (rate >= 4000 && rate <= 768000) q.sampleRate = rate;
                }
                if (f.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    int br = f.getInteger(MediaFormat.KEY_BIT_RATE);
                    if (br >= 1000 && br <= 100_000_000) q.bitrateBps = br;
                }
                if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    int ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (ch > 0 && ch <= 32) q.channels = ch;
                }
                // Bit depth: PCM encoding (API 24+) and the
                // bits-per-sample key some extractors set.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                        && f.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    q.bitDepth = bitDepthForPcmEncoding(
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING));
                }
                if (q.bitDepth == 0) {
                    try {
                        int bits = f.getInteger("bits-per-sample");
                        if (bits >= 4 && bits <= 32) q.bitDepth = bits;
                    } catch (Exception ignored) {}
                }
                break;
            }
        } catch (Exception ignored) {
        } finally {
            if (extractor != null) {
                try { extractor.release(); } catch (Exception ignored) {}
            }
        }

        MediaMetadataRetriever retriever = null;
        try {
            retriever = new MediaMetadataRetriever();
            if (content || uri.startsWith("file://")) retriever.setDataSource(ctx, u);
            else retriever.setDataSource(path);
            if (q.format == null) {
                normalizeFormat(null,
                        retriever.extractMetadata(
                                MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                        extensionOf(uri), q);
            }
            if (q.bitrateBps == 0) {
                Integer br = parseIntOrNull(retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_BITRATE));
                if (br != null && br >= 1000 && br <= 100_000_000) q.bitrateBps = br;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (q.bitDepth == 0) {
                    Integer bits = parseIntOrNull(retriever.extractMetadata(
                            MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE));
                    if (bits != null && bits >= 4 && bits <= 32) q.bitDepth = bits;
                }
                if (q.sampleRate == 0) {
                    Integer rate = parseIntOrNull(retriever.extractMetadata(
                            MediaMetadataRetriever.METADATA_KEY_SAMPLERATE));
                    if (rate != null && rate >= 4000 && rate <= 768000) {
                        q.sampleRate = rate;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (retriever != null) {
                try { retriever.release(); } catch (Exception ignored) {}
            }
        }
        if (!q.lossless) q.bitDepth = 0;
    }

    static int bitDepthForPcmEncoding(int encoding) {
        switch (encoding) {
            case AudioFormat.ENCODING_PCM_8BIT: return 8;
            case AudioFormat.ENCODING_PCM_16BIT: return 16;
            case AudioFormat.ENCODING_PCM_FLOAT: return 32;
            case 21: return 24; // ENCODING_PCM_24BIT_PACKED (API 31)
            case 22: return 32; // ENCODING_PCM_32BIT (API 31)
            default: return 0;
        }
    }

    static Integer parseIntOrNull(String v) {
        if (v == null) return null;
        try { return Integer.parseInt(v.trim()); } catch (Exception e) { return null; }
    }

    static String extensionOf(String uri) {
        if (uri == null) return null;
        String s = uri;
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        int slash = s.lastIndexOf('/');
        int dot = s.lastIndexOf('.');
        if (dot <= slash || dot == s.length() - 1) return null;
        String ext = s.substring(dot + 1).toLowerCase(Locale.US);
        return ext.length() <= 5 ? ext : null;
    }

    /** Map a codec description / mime / extension to a display
     *  format + lossless flag. Order matters (E-AC-3 before AC-3,
     *  WavPack before WAV, ALAC before AAC). Unknown stays null —
     *  the badge is omitted, never guessed. The extension alone
     *  only names unambiguous containers (never .m4a, which may
     *  hold AAC or ALAC). */
    static void normalizeFormat(String codec, String mime, String ext, Quality q) {
        if (q.format != null) return;
        String c = codec == null ? "" : codec.toLowerCase(Locale.US);
        String m = mime == null ? "" : mime.toLowerCase(Locale.US);
        String e = ext == null ? "" : ext;
        String all = c + " " + m;
        if (all.contains("flac") || e.equals("flac")) setFormat(q, "FLAC", true);
        else if (all.contains("alac") || all.contains("apple lossless")) setFormat(q, "ALAC", true);
        else if (all.contains("wavpack") || e.equals("wv")) setFormat(q, "WavPack", true);
        else if (all.contains("monkey") || e.equals("ape")) setFormat(q, "APE", true);
        else if (all.contains("truehd") || all.contains("true hd")) setFormat(q, "TrueHD", true);
        else if (all.contains("dts-hd") && all.contains("master")) setFormat(q, "DTS-HD MA", true);
        else if (all.contains("dsd") || e.equals("dsf") || e.equals("dff")) setFormat(q, "DSD", true);
        else if (all.contains("aiff") || e.equals("aif") || e.equals("aiff")) setFormat(q, "AIFF", true);
        else if (all.contains("wav") || e.equals("wav")) setFormat(q, "WAV", true);
        else if (all.contains("pcm")) setFormat(q, "PCM", true);
        else if (all.contains("mpeg audio layer 3") || all.contains("mp3")
                || m.equals("audio/mpeg") || e.equals("mp3")) setFormat(q, "MP3", false);
        else if (all.contains("eac3") || all.contains("e-ac-3")
                || all.contains("eac-3")) setFormat(q, "E-AC-3", false);
        else if (all.contains("ac-3") || all.contains("ac3")
                || all.contains("a52")) setFormat(q, "AC-3", false);
        else if (all.contains("dts")) setFormat(q, "DTS", false);
        else if (all.contains("opus") || e.equals("opus")) setFormat(q, "Opus", false);
        else if (all.contains("vorbis")) setFormat(q, "Vorbis", false);
        else if (all.contains("aac") || all.contains("mp4a")
                || m.equals("audio/mp4") || m.equals("audio/aac")
                || e.equals("aac")) setFormat(q, "AAC", false);
        else if (all.contains("windows media audio") || all.contains("wma")
                || e.equals("wma")) {
            setFormat(q, "WMA", all.contains("lossless"));
        } else if (all.contains("amr") || e.equals("amr")) setFormat(q, "AMR", false);
        else if (e.equals("ogg") || e.equals("oga")) setFormat(q, "OGG", false);
    }

    static void setFormat(Quality q, String format, boolean lossless) {
        q.format = format;
        q.lossless = lossless;
    }

    /** Badge labels for the UI, real values only, in display
     *  order: format (+ Lossless), bit depth, sample rate,
     *  bitrate. Empty while probing / when nothing is known. */
    static ArrayList<String> badges(android.content.Context ctx, Quality into) {
        ArrayList<String> badges = new ArrayList<>();
        if (into.format != null) {
            badges.add(into.lossless
                    ? into.format + " \u00b7 " + ctx.getString(R.string.audio_quality_lossless)
                    : into.format);
        }
        if (into.lossless && into.bitDepth > 0) {
            badges.add(ctx.getString(R.string.audio_quality_bit_depth, into.bitDepth));
        }
        if (into.sampleRate > 0) {
            badges.add(ctx.getString(R.string.audio_quality_sample_rate,
                    formatKhz(into.sampleRate)));
        }
        if (into.bitrateBps >= 1000) {
            badges.add(ctx.getString(R.string.audio_quality_bitrate,
                    Math.round(into.bitrateBps / 1000f)));
        }
        return badges;
    }

    static String formatKhz(int hz) {
        if (hz % 1000 == 0) return String.valueOf(hz / 1000);
        String s = String.format(Locale.US, "%.3f", hz / 1000.0);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }
}
