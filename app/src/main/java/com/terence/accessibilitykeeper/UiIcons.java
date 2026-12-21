package com.terence.accessibilitykeeper;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

final class UiIcons {

    static final int HOME = 1;
    static final int HOME_FILLED = 2;
    static final int SHIELD = 3;
    static final int SHIELD_FILLED = 4;
    static final int LOGS = 5;
    static final int LOGS_FILLED = 6;
    static final int SETTINGS = 7;
    static final int SETTINGS_FILLED = 8;
    static final int PLAY = 9;
    static final int STOP = 10;
    static final int PAUSE = 11;
    static final int REFRESH = 12;
    static final int CHECK_CIRCLE = 13;
    static final int WARN = 14;
    static final int ERROR = 15;
    static final int INFO = 16;
    static final int SEARCH = 17;
    static final int CLOSE = 18;
    static final int PLUS = 19;
    static final int CHEVRON_RIGHT = 20;
    static final int BACK = 21;
    static final int COPY = 22;
    static final int EXPORT = 23;
    static final int IMPORT = 24;
    static final int PALETTE = 25;
    static final int KEY = 26;
    static final int PHONE = 27;
    static final int FLASH = 28;
    static final int CLOCK = 29;
    static final int TRASH = 30;
    static final int HELP = 31;
    static final int EXTERNAL = 32;
    static final int CHECK = 33;
    static final int EXPAND = 34;

    static Drawable get(Context c, int type, int color, float sizeDp) {
        return new VectorIconDrawable(type, color, UiTheme.dp(c, sizeDp));
    }

    private static final class VectorIconDrawable extends Drawable {
        private final int type;
        private final int sizePx;
        private final Paint stroke;
        private final Paint fill;

        VectorIconDrawable(int type, int color, int sizePx) {
            this.type = type;
            this.sizePx = sizePx;
            stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setColor(color);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);

            fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(color);
            fill.setStyle(Paint.Style.FILL);
        }

        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float w = b.width() > 0 ? b.width() : sizePx;
            float h = b.height() > 0 ? b.height() : sizePx;
            float s = Math.min(w, h) / 24f;
            float ox = b.left + (w - 24f * s) * 0.5f;
            float oy = b.top + (h - 24f * s) * 0.5f;

            canvas.save();
            canvas.translate(ox, oy);
            canvas.scale(s, s);
            stroke.setStrokeWidth(2.0f);

            switch (type) {
                case HOME:
                case HOME_FILLED: {
                    Path p = new Path();
                    p.moveTo(4f, 10.5f);
                    p.lineTo(12f, 4f);
                    p.lineTo(20f, 10.5f);
                    p.lineTo(20f, 19.5f);
                    p.quadTo(20f, 20.5f, 19f, 20.5f);
                    p.lineTo(14.5f, 20.5f);
                    p.lineTo(14.5f, 14.5f);
                    p.lineTo(9.5f, 14.5f);
                    p.lineTo(9.5f, 20.5f);
                    p.lineTo(5f, 20.5f);
                    p.quadTo(4f, 20.5f, 4f, 19.5f);
                    p.close();
                    canvas.drawPath(p, type == HOME_FILLED ? fill : stroke);
                    break;
                }
                case SHIELD:
                case SHIELD_FILLED: {
                    Path p = new Path();
                    p.moveTo(12f, 3f);
                    p.lineTo(19.5f, 6f);
                    p.lineTo(19.5f, 12f);
                    p.cubicTo(19.5f, 16.5f, 16.2f, 19.8f, 12f, 21.2f);
                    p.cubicTo(7.8f, 19.8f, 4.5f, 16.5f, 4.5f, 12f);
                    p.lineTo(4.5f, 6f);
                    p.close();
                    if (type == SHIELD_FILLED) {
                        canvas.drawPath(p, fill);
                    } else {
                        canvas.drawPath(p, stroke);
                        canvas.drawLine(9f, 12.2f, 11.2f, 14.4f, stroke);
                        canvas.drawLine(11.2f, 14.4f, 15.5f, 9.8f, stroke);
                    }
                    break;
                }
                case LOGS:
                case LOGS_FILLED: {
                    RectF r = new RectF(4.5f, 3.5f, 19.5f, 20.5f);
                    if (type == LOGS_FILLED) {
                        canvas.drawRoundRect(r, 3f, 3f, fill);
                        Paint cut = new Paint(stroke);
                        cut.setColor(0xFFFFFFFF);
                        cut.setAlpha(210);
                        canvas.drawLine(8f, 8.5f, 16f, 8.5f, cut);
                        canvas.drawLine(8f, 12f, 16f, 12f, cut);
                        canvas.drawLine(8f, 15.5f, 13.2f, 15.5f, cut);
                    } else {
                        canvas.drawRoundRect(r, 3f, 3f, stroke);
                        canvas.drawLine(8f, 8.5f, 16f, 8.5f, stroke);
                        canvas.drawLine(8f, 12f, 16f, 12f, stroke);
                        canvas.drawLine(8f, 15.5f, 13.2f, 15.5f, stroke);
                    }
                    break;
                }
                case SETTINGS:
                case SETTINGS_FILLED: {
                    Paint p = type == SETTINGS_FILLED ? fill : stroke;
                    canvas.drawCircle(12f, 12f, 3.2f, stroke);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4.0;
                        float x1 = (float) (12 + Math.cos(a) * 6.2);
                        float y1 = (float) (12 + Math.sin(a) * 6.2);
                        float x2 = (float) (12 + Math.cos(a) * 8.6);
                        float y2 = (float) (12 + Math.sin(a) * 8.6);
                        canvas.drawLine(x1, y1, x2, y2, stroke);
                    }
                    if (type == SETTINGS_FILLED) {
                        canvas.drawCircle(12f, 12f, 6.2f, stroke);
                        canvas.drawCircle(12f, 12f, 2.5f, p);
                    } else {
                        canvas.drawCircle(12f, 12f, 6.2f, stroke);
                    }
                    break;
                }
                case PLAY: {
                    Path p = new Path();
                    p.moveTo(8f, 5.8f);
                    p.lineTo(18.8f, 12f);
                    p.lineTo(8f, 18.2f);
                    p.close();
                    canvas.drawPath(p, fill);
                    break;
                }
                case STOP: {
                    canvas.drawRoundRect(new RectF(6.5f, 6.5f, 17.5f, 17.5f), 2.5f, 2.5f, fill);
                    break;
                }
                case PAUSE: {
                    canvas.drawRoundRect(new RectF(6.5f, 5.5f, 10.2f, 18.5f), 1.5f, 1.5f, fill);
                    canvas.drawRoundRect(new RectF(13.8f, 5.5f, 17.5f, 18.5f), 1.5f, 1.5f, fill);
                    break;
                }
                case REFRESH: {
                    RectF arc = new RectF(5f, 5f, 19f, 19f);
                    canvas.drawArc(arc, -45f, 285f, false, stroke);
                    canvas.drawLine(17f, 5f, 19.5f, 8.2f, stroke);
                    canvas.drawLine(19.5f, 8.2f, 15.8f, 9.2f, stroke);
                    break;
                }
                case CHECK_CIRCLE: {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke);
                    canvas.drawLine(8.5f, 12.2f, 11f, 14.8f, stroke);
                    canvas.drawLine(11f, 14.8f, 16f, 9.5f, stroke);
                    break;
                }
                case WARN: {
                    Path p = new Path();
                    p.moveTo(12f, 4f);
                    p.lineTo(20.5f, 19.2f);
                    p.lineTo(3.5f, 19.2f);
                    p.close();
                    canvas.drawPath(p, stroke);
                    canvas.drawLine(12f, 9.5f, 12f, 13.8f, stroke);
                    canvas.drawCircle(12f, 16.5f, 0.9f, fill);
                    break;
                }
                case ERROR: {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke);
                    canvas.drawLine(9f, 9f, 15f, 15f, stroke);
                    canvas.drawLine(15f, 9f, 9f, 15f, stroke);
                    break;
                }
                case INFO: {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke);
                    canvas.drawCircle(12f, 8.4f, 0.95f, fill);
                    canvas.drawLine(12f, 11.2f, 12f, 16.2f, stroke);
                    break;
                }
                case SEARCH: {
                    canvas.drawCircle(10.8f, 10.8f, 6.2f, stroke);
                    canvas.drawLine(15.4f, 15.4f, 19.8f, 19.8f, stroke);
                    break;
                }
                case CLOSE: {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, stroke);
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, stroke);
                    break;
                }
                case PLUS: {
                    canvas.drawLine(12f, 5.5f, 12f, 18.5f, stroke);
                    canvas.drawLine(5.5f, 12f, 18.5f, 12f, stroke);
                    break;
                }
                case CHEVRON_RIGHT: {
                    canvas.drawLine(9.5f, 6.5f, 15f, 12f, stroke);
                    canvas.drawLine(15f, 12f, 9.5f, 17.5f, stroke);
                    break;
                }
                case BACK: {
                    canvas.drawLine(19f, 12f, 5.5f, 12f, stroke);
                    canvas.drawLine(11.5f, 6f, 5.5f, 12f, stroke);
                    canvas.drawLine(5.5f, 12f, 11.5f, 18f, stroke);
                    break;
                }
                case COPY: {
                    canvas.drawRoundRect(new RectF(9f, 8f, 18.5f, 19.5f), 2f, 2f, stroke);
                    Path p = new Path();
                    p.moveTo(15f, 8f);
                    p.lineTo(15f, 6f);
                    p.quadTo(15f, 4.5f, 13.5f, 4.5f);
                    p.lineTo(7f, 4.5f);
                    p.quadTo(5.5f, 4.5f, 5.5f, 6f);
                    p.lineTo(5.5f, 14.5f);
                    p.quadTo(5.5f, 16f, 7f, 16f);
                    p.lineTo(9f, 16f);
                    canvas.drawPath(p, stroke);
                    break;
                }
                case EXPORT: {
                    canvas.drawLine(12f, 15f, 12f, 4.8f, stroke);
                    canvas.drawLine(8f, 8.8f, 12f, 4.8f, stroke);
                    canvas.drawLine(12f, 4.8f, 16f, 8.8f, stroke);
                    Path p = new Path();
                    p.moveTo(5f, 14f);
                    p.lineTo(5f, 18f);
                    p.quadTo(5f, 19.5f, 6.5f, 19.5f);
                    p.lineTo(17.5f, 19.5f);
                    p.quadTo(19f, 19.5f, 19f, 18f);
                    p.lineTo(19f, 14f);
                    canvas.drawPath(p, stroke);
                    break;
                }
                case IMPORT: {
                    canvas.drawLine(12f, 4.8f, 12f, 15f, stroke);
                    canvas.drawLine(8f, 11f, 12f, 15f, stroke);
                    canvas.drawLine(12f, 15f, 16f, 11f, stroke);
                    Path p = new Path();
                    p.moveTo(5f, 14f);
                    p.lineTo(5f, 18f);
                    p.quadTo(5f, 19.5f, 6.5f, 19.5f);
                    p.lineTo(17.5f, 19.5f);
                    p.quadTo(19f, 19.5f, 19f, 18f);
                    p.lineTo(19f, 14f);
                    canvas.drawPath(p, stroke);
                    break;
                }
                case PALETTE: {
                    canvas.drawCircle(12f, 12f, 8.5f, stroke);
                    canvas.drawCircle(9.2f, 9.5f, 1.3f, fill);
                    canvas.drawCircle(14.5f, 9.2f, 1.3f, fill);
                    canvas.drawCircle(9.2f, 14.5f, 1.3f, fill);
                    canvas.drawCircle(15.2f, 14.2f, 1.8f, fill);
                    break;
                }
                case KEY: {
                    canvas.drawCircle(8.5f, 12f, 4f, stroke);
                    canvas.drawLine(12.5f, 12f, 20f, 12f, stroke);
                    canvas.drawLine(17f, 12f, 17f, 15f, stroke);
                    canvas.drawLine(19.5f, 12f, 19.5f, 14.5f, stroke);
                    break;
                }
                case PHONE: {
                    canvas.drawRoundRect(new RectF(7f, 3.5f, 17f, 20.5f), 2.5f, 2.5f, stroke);
                    canvas.drawLine(10.5f, 17.5f, 13.5f, 17.5f, stroke);
                    break;
                }
                case FLASH: {
                    Path p = new Path();
                    p.moveTo(13.5f, 3.5f);
                    p.lineTo(6.5f, 13f);
                    p.lineTo(11.8f, 13f);
                    p.lineTo(10.5f, 20.5f);
                    p.lineTo(17.5f, 11f);
                    p.lineTo(12.2f, 11f);
                    p.close();
                    canvas.drawPath(p, stroke);
                    break;
                }
                case CLOCK: {
                    canvas.drawCircle(12f, 12f, 8.6f, stroke);
                    canvas.drawLine(12f, 7.5f, 12f, 12.2f, stroke);
                    canvas.drawLine(12f, 12.2f, 15.5f, 14f, stroke);
                    break;
                }
                case TRASH: {
                    canvas.drawLine(5f, 7f, 19f, 7f, stroke);
                    canvas.drawLine(9.5f, 4.5f, 14.5f, 4.5f, stroke);
                    canvas.drawRoundRect(new RectF(7f, 7f, 17f, 19.5f), 1.8f, 1.8f, stroke);
                    canvas.drawLine(10.2f, 10.5f, 10.2f, 16.2f, stroke);
                    canvas.drawLine(13.8f, 10.5f, 13.8f, 16.2f, stroke);
                    break;
                }
                case HELP: {
                    canvas.drawCircle(12f, 12f, 8.8f, stroke);
                    Path p = new Path();
                    p.moveTo(9.5f, 9.6f);
                    p.cubicTo(9.5f, 7.8f, 14.5f, 7.8f, 14.5f, 10.1f);
                    p.cubicTo(14.5f, 11.8f, 12f, 12f, 12f, 13.6f);
                    canvas.drawPath(p, stroke);
                    canvas.drawCircle(12f, 16.4f, 0.9f, fill);
                    break;
                }
                case EXTERNAL: {
                    canvas.drawLine(14f, 5.5f, 19f, 5.5f, stroke);
                    canvas.drawLine(19f, 5.5f, 19f, 10.5f, stroke);
                    canvas.drawLine(11.5f, 13f, 19f, 5.5f, stroke);
                    Path p = new Path();
                    p.moveTo(11f, 6.5f);
                    p.lineTo(6.5f, 6.5f);
                    p.quadTo(5f, 6.5f, 5f, 8f);
                    p.lineTo(5f, 17.5f);
                    p.quadTo(5f, 19f, 6.5f, 19f);
                    p.lineTo(16f, 19f);
                    p.quadTo(17.5f, 19f, 17.5f, 17.5f);
                    p.lineTo(17.5f, 13.5f);
                    canvas.drawPath(p, stroke);
                    break;
                }
                case CHECK: {
                    stroke.setStrokeWidth(2.4f);
                    canvas.drawLine(5.5f, 12.5f, 10f, 17f, stroke);
                    canvas.drawLine(10f, 17f, 18.5f, 7.5f, stroke);
                    break;
                }
                case EXPAND: {
                    canvas.drawLine(6.5f, 9.5f, 12f, 15f, stroke);
                    canvas.drawLine(12f, 15f, 17.5f, 9.5f, stroke);
                    break;
                }
            }
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { stroke.setAlpha(alpha); fill.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); fill.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}