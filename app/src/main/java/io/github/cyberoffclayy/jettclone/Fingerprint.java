package io.github.cyberoffclayy.jettclone;

/** Preset sidik jari per clone: user-agent, layar, bahasa/zona waktu. */
final class Fingerprint {

    private Fingerprint() {}

    static final String[] UA_NAMES = {
            "Bawaan perangkat",
            "Android 14 • Chrome 131 Mobile",
            "Android 13 • Chrome 120 Mobile",
            "iPhone • Safari 17",
            "iPad • Safari 17",
            "Windows • Chrome 131 Desktop",
            "macOS • Safari 17 Desktop",
            "Linux • Firefox 133 Desktop"
    };

    static final String[] UA_VALUES = {
            null,
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1",
            "Mozilla/5.0 (iPad; CPU OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_4) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Safari/605.1.15",
            "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0"
    };

    static final String[] SCREEN_NAMES = {
            "Bawaan perangkat",
            "1080 × 2400 px",
            "1080 × 2340 px",
            "1179 × 2556 px",
            "1440 × 3120 px",
            "1920 × 1080 px (desktop)"
    };
    // {width, height, devicePixelRatio x100}
    static final int[][] SCREEN_VALUES = {
            null, {1080, 2400, 262}, {1080, 2340, 262},
            {1179, 2556, 300}, {1440, 3120, 350}, {1920, 1080, 100}
    };

    static final String[] LOCALE_NAMES = {
            "Bawaan perangkat",
            "id-ID • Asia/Jakarta",
            "en-SG • Asia/Singapore",
            "en-US • America/New_York",
            "en-GB • Europe/London",
            "ja-JP • Asia/Tokyo",
            "ms-MY • Asia/Kuala_Lumpur"
    };
    static final String[][] LOCALE_VALUES = {
            null,
            {"id-ID", "Asia/Jakarta"},
            {"en-SG", "Asia/Singapore"},
            {"en-US", "America/New_York"},
            {"en-GB", "Europe/London"},
            {"ja-JP", "Asia/Tokyo"},
            {"ms-MY", "Asia/Kuala_Lumpur"}
    };

    /**
     * Skrip penyamaran yang disuntikkan ke halaman. Ini penyamaran di
     * permukaan (navigator/screen/Intl/canvas/WebRTC), bukan jaminan
     * anti-deteksi penuh — situs canggih masih bisa melihat sinyal lain.
     */
    static String injectionScript(CloneStore.Settings s, int clone) {
        StringBuilder js = new StringBuilder();
        js.append("(function(){try{");
        if (s.localePreset > 0 && s.localePreset < LOCALE_VALUES.length) {
            String lang = LOCALE_VALUES[s.localePreset][0];
            String tz = LOCALE_VALUES[s.localePreset][1];
            js.append("Object.defineProperty(navigator,'language',{get:function(){return '")
              .append(lang).append("';}});");
            js.append("Object.defineProperty(navigator,'languages',{get:function(){return ['")
              .append(lang).append("'];}});");
            js.append("var _dtf=Intl.DateTimeFormat;Intl.DateTimeFormat=function(l,o){o=o||{};o.timeZone='")
              .append(tz).append("';return new _dtf(l,o);};");
            js.append("Intl.DateTimeFormat.prototype=_dtf.prototype;");
            js.append("var _ro=_dtf.prototype.resolvedOptions;_dtf.prototype.resolvedOptions=function(){var r=_ro.call(this);r.timeZone='")
              .append(tz).append("';return r;};");
        }
        if (s.screenPreset > 0 && s.screenPreset < SCREEN_VALUES.length) {
            int[] v = SCREEN_VALUES[s.screenPreset];
            js.append("Object.defineProperty(screen,'width',{get:function(){return ")
              .append(v[0]).append(";}});");
            js.append("Object.defineProperty(screen,'height',{get:function(){return ")
              .append(v[1]).append(";}});");
            js.append("Object.defineProperty(screen,'availWidth',{get:function(){return ")
              .append(v[0]).append(";}});");
            js.append("Object.defineProperty(screen,'availHeight',{get:function(){return ")
              .append(v[1]).append(";}});");
            js.append("Object.defineProperty(window,'devicePixelRatio',{get:function(){return ")
              .append(v[2] / 100.0).append(";}});");
        }
        if (s.canvasSpoof) {
            // Acak ringan hasil canvas per clone + blokir WebRTC (anti bocor IP lokal).
            js.append("var seed=").append(1234567 + clone * 7919).append(";");
            js.append("var _tdu=HTMLCanvasElement.prototype.toDataURL;"
                    + "HTMLCanvasElement.prototype.toDataURL=function(){try{"
                    + "var ctx=this.getContext('2d');if(ctx){var d=ctx.getImageData(0,0,1,1);"
                    + "d.data[0]=(d.data[0]+(seed%7))%256;ctx.putImageData(d,0,0);}}catch(e){}"
                    + "return _tdu.apply(this,arguments);};");
            js.append("try{window.RTCPeerConnection=function(){throw new Error('WebRTC diblokir JettClone');};}catch(e){}");
            js.append("try{window.webkitRTCPeerConnection=window.RTCPeerConnection;}catch(e){}");
        }
        js.append("}catch(e){}})();");
        return js.toString();
    }

    /** Domain iklan/pelacak umum untuk Blokir Pelacak & Iklan. */
    static final String[] AD_DOMAINS = {
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "adservice.google.com",
            "facebook.net", "connect.facebook.net", "analytics.twitter.com",
            "ads.twitter.com", "amazon-adsystem.com", "adnxs.com", "adsrvr.org",
            "criteo.com", "criteo.net", "taboola.com", "outbrain.com",
            "scorecardresearch.com", "quantserve.com", "moatads.com",
            "adsafeprotected.com", "pubmatic.com", "rubiconproject.com",
            "openx.net", "smartadserver.com", "yieldmo.com", "sharethrough.com",
            "hotjar.com", "fullstory.com", "mixpanel.com", "segment.io",
            "amplitude.com", "branch.io", "appsflyer.com", "adjust.com",
            "adcolony.com", "applovin.com", "unityads.unity3d.com",
            "vungle.com", "chartbeat.com", "parsely.com", "newrelic.com",
            "nr-data.net", "sentry.io", "bugsnag.com", "clarity.ms",
            "yandex.ru/metrika", "mc.yandex.ru", "ads.yahoo.com",
            "advertising.com", "bidswitch.net", "casalemedia.com",
            "indexww.com", "lijit.com", "media.net", "mgid.com",
            "revcontent.com", "zergnet.com", "popads.net", "propellerads.com",
            "exoclick.com", "juicyads.com", "trafficjunky.net"
    };

    static boolean isAdDomain(String host) {
        if (host == null) return false;
        String h = host.toLowerCase();
        for (String d : AD_DOMAINS) {
            if (h.equals(d) || h.endsWith("." + d)) return true;
        }
        return false;
    }
}
