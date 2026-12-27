package com.almog.nocturnetv;

import java.util.Base64;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import org.json.JSONException;
import org.json.JSONObject;

/** Fixed 16:9 RGB565 samples. The launcher never decodes a third-party container or follows a URL. */
final class PackScreenshot {
    final int width,height;
    private final byte[] data;
    private final String encoded;

    PackScreenshot(JSONObject image) throws JSONException {
        if (image.length()!=2 || !(image.opt("width") instanceof Integer) || !(image.opt("rgb565") instanceof String))
            throw new JSONException("Screenshot fields");
        width=image.getInt("width");
        if (width!=80 && width!=96 && width!=128 && width!=160 && width!=192 && width!=256 && width!=320)
            throw new JSONException("Screenshot size");
        height=width*9/16;
        encoded=image.getString("rgb565");
        if (encoded.length()<12 || encoded.length()>13700) throw new JSONException("Screenshot length");
        data=new byte[width*height*2];
        Inflater inflater=new Inflater();
        try {
            byte[] block=Base64.getDecoder().decode(encoded);
            if (!Base64.getEncoder().encodeToString(block).equals(encoded)) throw new JSONException("Screenshot encoding");
            inflater.setInput(block);
            int offset=0;
            while (offset<data.length && !inflater.finished()) {
                int n=inflater.inflate(data,offset,data.length-offset);
                if (n==0) throw new JSONException("Screenshot incomplete");
                offset+=n;
            }
            if (offset!=data.length || !inflater.finished() || inflater.getRemaining()!=0)
                throw new JSONException("Screenshot size mismatch");
        } catch (IllegalArgumentException | DataFormatException invalid) { throw new JSONException("Screenshot data"); }
        finally { inflater.end(); }
    }

    int[] pixels() {
        int[] out=new int[width*height];
        for (int i=0;i<out.length;i++) {
            int rgb=(data[i*2]&255)<<8 | (data[i*2+1]&255);
            out[i]=0xff000000 | ((rgb>>11)*255/31)<<16 | (((rgb>>5)&63)*255/63)<<8 | (rgb&31)*255/31;
        }
        return out;
    }
    JSONObject json() throws JSONException { return new JSONObject().put("width",width).put("rgb565",encoded); }
}
