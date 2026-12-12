import dev.padviewer.render.PadState;
import dev.padviewer.render.Skin;
import dev.padviewer.render.SkinStyle;
import dev.padviewer.render.Skins;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Renders every skin idle and with sample input into one contact sheet. */
public final class Preview {
    /** Reference photo placed in skin space, as the app does when importing it. */
    static BufferedImage placed(Skin sk, String dir, boolean cut) throws Exception {
        BufferedImage ph = ImageIO.read(new File(dir + "/" + sk.id() + ".jpg"));
        float[] r = sk.photoRef();
        float s = r[2] * (r[0] / ph.getWidth());
        BufferedImage out = new BufferedImage(1000, 720, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (cut) {
            // cut out with the traced silhouette (anti-aliased mask)
            BufferedImage mask = new BufferedImage(1000, 720, BufferedImage.TYPE_INT_ARGB);
            Graphics2D mg = mask.createGraphics();
            new AwtGfx(mg).fill(sk.silhouette(), 0xFFFFFFFF);
            mg.dispose();
            g.drawImage(mask, 0, 0, null);
            g.setComposite(AlphaComposite.SrcIn);
        }
        g.drawImage(ph, Math.round(r[3]), Math.round(r[4]), Math.round(ph.getWidth() * s), Math.round(ph.getHeight() * s), null);
        g.dispose();
        return out;
    }

    static void photoSheet(String out, float scale, boolean align, String dir) throws Exception {
        int cw = Math.round(1000 * scale), ch = Math.round(720 * scale);
        PadState busy = busyState();
        BufferedImage img = new BufferedImage(cw * 2, ch * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x7A8592));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        for (int i = 0; i < 4; i++) {
            Skin sk = Skins.create(Skins.IDS[i]);
            Graphics2D gg = (Graphics2D) g.create();
            gg.translate((i % 2) * cw, (i / 2) * ch);
            gg.scale(scale, scale);
            if (align) {
                gg.drawImage(placed(sk, dir, false), 0, 0, null);
                gg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
                sk.draw(new AwtGfx(gg), new PadState(), new SkinStyle());
            } else {
                SkinStyle st = new SkinStyle();
                st.photoMode = true;
                st.photo = placed(sk, dir, true);
                sk.draw(new AwtGfx(gg), busy, st);
            }
            gg.dispose();
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    /** Each D-pad direction on its own, flat and over the photo, for every design. */
    static void dpadSheet(String out, String dir) throws Exception {
        int[] dirs = {PadState.UP, PadState.DOWN, PadState.LEFT, PadState.RIGHT};
        float k = 0.5f;
        BufferedImage img = new BufferedImage(8 * 180, 4 * 180, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x7A8592));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        float[][] centers = {{203, 300}, {221, 296}, {388, 426}, {386, 368}};
        for (int r = 0; r < 4; r++) {
            Skin sk = Skins.create(Skins.IDS[r]);
            BufferedImage ph = placed(sk, dir, true);
            for (int c = 0; c < 8; c++) {
                PadState s = new PadState();
                s.btn[dirs[c % 4]] = true;
                SkinStyle st = new SkinStyle();
                if (c >= 4) { st.photoMode = true; st.photo = ph; }
                Graphics2D gg = (Graphics2D) g.create();
                gg.translate(c * 180, r * 180);
                gg.clipRect(0, 0, 180, 180);
                gg.scale(1.0, 1.0);
                gg.translate(90 - centers[r][0] * 1.0, 90 - centers[r][1] * 1.0);
                sk.draw(new AwtGfx(gg), s, st);
                gg.dispose();
            }
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static PadState busyState() {
        PadState busy = new PadState();
        busy.btn[PadState.A] = true;
        busy.btn[PadState.Y] = true;
        busy.btn[PadState.R1] = true;
        busy.btn[PadState.UP] = true;
        busy.btn[PadState.RIGHT] = true;
        busy.btn[PadState.R3] = true;
        busy.btn[PadState.START] = true;
        busy.btn[PadState.C] = true;
        busy.btn[PadState.M2] = true;
        busy.btn[PadState.LM] = true;
        busy.lx = -0.7f;
        busy.ly = -0.55f;
        busy.rx = 0.35f;
        busy.ry = 0.9f;
        busy.lt = 0.35f;
        busy.rt = 1f;
        busy.touch[0] = true;
        busy.touchX[0] = 0.3f;
        busy.touchY[0] = 0.6f;
        return busy;
    }

    /** 2x2 sheet of idle designs, for comparing shapes. */
    static void grid(String out, float scale) throws Exception {
        int cw = Math.round(1000 * scale), ch = Math.round(720 * scale);
        BufferedImage img = new BufferedImage(cw * 2, ch * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x7A8592));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        for (int i = 0; i < 4; i++) {
            Graphics2D gg = (Graphics2D) g.create();
            gg.translate((i % 2) * cw, (i / 2) * ch);
            gg.scale(scale, scale);
            Skins.create(Skins.IDS[i]).draw(new AwtGfx(gg), new PadState(), new SkinStyle());
            gg.dispose();
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "preview.png";
        float scale = args.length > 1 ? Float.parseFloat(args[1]) : 0.5f;
        String only = args.length > 2 ? args[2] : null;
        if ("grid".equals(only)) {
            grid(out, scale);
            return;
        }
        if ("dpad".equals(only)) {
            dpadSheet(out, args.length > 3 ? args[3] : "photos");
            return;
        }
        if ("align".equals(only) || "photo".equals(only)) {
            photoSheet(out, scale, "align".equals(only), args.length > 3 ? args[3] : "photos");
            return;
        }
        String[] ids = only != null ? new String[]{only} : Skins.IDS;

        PadState idle = new PadState();
        PadState busy = new PadState();
        busy.btn[PadState.A] = true;
        busy.btn[PadState.Y] = true;
        busy.btn[PadState.R1] = true;
        busy.btn[PadState.UP] = true;
        busy.btn[PadState.RIGHT] = true;
        busy.btn[PadState.R3] = true;
        busy.btn[PadState.START] = true;
        busy.btn[PadState.C] = true;
        busy.btn[PadState.M2] = true;
        busy.btn[PadState.LM] = true;
        busy.lx = -0.7f;
        busy.ly = -0.55f;
        busy.rx = 0.35f;
        busy.ry = 0.9f;
        busy.lt = 0.35f;
        busy.rt = 1f;
        busy.touch[0] = true;
        busy.touchX[0] = 0.3f;
        busy.touchY[0] = 0.6f;

        SkinStyle st = new SkinStyle();
        SkinStyle plate = new SkinStyle();
        plate.plate = true;
        plate.pressed = 0xFFFF4F8B;
        plate.analog = 0xFFFFB020;

        int cw = Math.round(1000 * scale), ch = Math.round(720 * scale);
        BufferedImage img = new BufferedImage(cw * 3, ch * ids.length, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x5A6470));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        for (int r = 0; r < ids.length; r++) {
            Skin sk = Skins.create(ids[r]);
            PadState[] states = {idle, busy, busy};
            SkinStyle[] styles = {st, st, plate};
            for (int c = 0; c < 3; c++) {
                Graphics2D gg = (Graphics2D) g.create();
                gg.translate(c * cw, r * ch);
                gg.scale(scale, scale);
                sk.draw(new AwtGfx(gg), states[c], styles[c]);
                gg.dispose();
            }
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }
}
