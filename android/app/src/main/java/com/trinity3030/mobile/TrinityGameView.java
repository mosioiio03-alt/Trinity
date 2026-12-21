package com.trinity3030.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** A self-contained, touch-playable retro raycaster for the first Android APK. */
final class TrinityGameView extends View {
    private static final float VW = 1280f;
    private static final float VH = 720f;
    private static final int RAYS = 320;
    private static final float RAY_STEP = VW / RAYS;
    private static final String[] MAP = {
        "################", "#......#.......#", "#......#.......#",
        "#..............#", "#.##...........#", "#........#.....#",
        "#........#.....#", "#..............#", "#......##......#",
        "#......##......#", "#..............#", "#.....#........#",
        "#.....#........#", "#..............#", "#..............#",
        "################"
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] depth = new float[RAYS];
    private final List<Demon> demons = new ArrayList<>();
    private float scale = 1f, offsetX, offsetY;
    private float playerX, playerY, yaw;
    private float stickX, stickY;
    private float fireCooldown, damageFlash, muzzleFlash;
    private float moveAnchorX, moveAnchorY, lastLookX;
    private int movePointer = -1, lookPointer = -1, firePointer = -1;
    private int mode = 0; // 0 title, 1 game, 2 result
    private int health, kills, wave;
    private long lastFrame;
    private boolean paused;

    TrinityGameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        setFocusable(true);
        lastFrame = System.nanoTime();
    }

    void resumeGame() {
        paused = false;
        lastFrame = System.nanoTime();
        postInvalidateOnAnimation();
    }

    void pauseGame() {
        paused = true;
    }

    private void startRun() {
        playerX = 7.5f;
        playerY = 7.5f;
        yaw = 0f;
        health = 100;
        kills = 0;
        wave = 1;
        stickX = stickY = 0f;
        demons.clear();
        spawnWave();
        mode = 1;
    }

    private void spawnWave() {
        int count = wave + 2;
        float[][] positions = {
            {3.5f, 7.5f}, {11.5f, 7.5f}, {5.5f, 6.5f},
            {9.5f, 6.5f}, {4.5f, 3.5f}, {11.5f, 11.5f}, {3.5f, 12.5f}
        };
        for (int i = 0; i < count; i++) {
            float[] p = positions[(i + wave - 1) % positions.length];
            demons.add(new Demon(p[0], p[1]));
        }
    }

    @Override
    protected void onDraw(Canvas raw) {
        super.onDraw(raw);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        scale = Math.min(w / VW, h / VH);
        offsetX = (w - VW * scale) * 0.5f;
        offsetY = (h - VH * scale) * 0.5f;
        raw.drawColor(Color.rgb(5, 7, 12));
        Canvas canvas = raw;
        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0f, (now - lastFrame) / 1_000_000_000f));
        lastFrame = now;
        if (!paused && mode == 1) update(dt);
        drawWorld(canvas);
        if (mode == 0) drawTitle(canvas);
        else if (mode == 1) drawHud(canvas);
        else drawResult(canvas);
        canvas.restore();
        if (!paused) postInvalidateDelayed(16);
    }

    private void update(float dt) {
        float forward = stickY;
        float strafe = stickX;
        float speed = 3.0f;
        float dx = (float) (Math.cos(yaw) * forward - Math.sin(yaw) * strafe) * speed * dt;
        float dy = (float) (Math.sin(yaw) * forward + Math.cos(yaw) * strafe) * speed * dt;
        if (!blocked(playerX + dx, playerY)) playerX += dx;
        if (!blocked(playerX, playerY + dy)) playerY += dy;

        fireCooldown = Math.max(0f, fireCooldown - dt);
        muzzleFlash = Math.max(0f, muzzleFlash - dt * 8f);
        damageFlash = Math.max(0f, damageFlash - dt * 1.4f);
        if (firePointer >= 0 && fireCooldown <= 0f) fire();

        for (Demon d : demons) {
            float vx = playerX - d.x, vy = playerY - d.y;
            float distance = (float) Math.sqrt(vx * vx + vy * vy);
            d.attack -= dt;
            if (distance > 0.95f && distance > 0.001f) {
                float step = Math.min(1f, 1.05f * dt / distance);
                float nx = d.x + vx * step, ny = d.y + vy * step;
                if (!blocked(nx, d.y)) d.x = nx;
                if (!blocked(d.x, ny)) d.y = ny;
            } else if (distance <= 1.0f && d.attack <= 0f) {
                d.attack = 0.8f;
                health = Math.max(0, health - 8);
                damageFlash = 0.8f;
                if (health == 0) mode = 2;
            }
        }
        if (demons.isEmpty() && mode == 1) {
            if (wave >= 3) mode = 2;
            else {
                wave++;
                spawnWave();
            }
        }
    }

    private void fire() {
        fireCooldown = 0.24f;
        muzzleFlash = 1f;
        Demon target = null;
        float nearest = Float.MAX_VALUE;
        for (Demon d : demons) {
            float rx = d.x - playerX, ry = d.y - playerY;
            float[] camera = cameraSpace(rx, ry);
            if (camera[1] <= 0.25f || camera[1] > 13f) continue;
            float sx = VW * 0.5f * (1f + camera[0] / camera[1]);
            float sprite = Math.abs(VH / camera[1]) * 0.32f;
            if (Math.abs(sx - VW * 0.5f) < Math.max(12f, sprite * 0.46f)
                    && camera[1] < nearest) {
                target = d;
                nearest = camera[1];
            }
        }
        if (target != null) {
            target.hp -= 34;
            if (target.hp <= 0) {
                demons.remove(target);
                kills++;
            }
        }
    }

    private void drawWorld(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(14, 18, 29));
        c.drawRect(0, 0, VW, VH * 0.5f, paint);
        paint.setColor(Color.rgb(39, 31, 32));
        c.drawRect(0, VH * 0.5f, VW, VH, paint);

        // Faint receding floor seams reinforce the old-school 3D depth.
        paint.setStrokeWidth(1f);
        for (int i = 1; i <= 9; i++) {
            float y = VH * 0.5f + i * i * 4.2f;
            paint.setColor(Color.argb(Math.min(90, 18 + i * 7), 175, 102, 66));
            c.drawLine(0, y, VW, y, paint);
        }
        paint.setColor(Color.argb(55, 191, 114, 77));
        for (int x = -640; x <= 1920; x += 160) c.drawLine(VW / 2, VH / 2, x, VH, paint);

        for (int col = 0; col < RAYS; col++) {
            float cameraX = 2f * col / RAYS - 1f;
            float rayX = (float) Math.cos(yaw) - (float) Math.sin(yaw) * 0.70f * cameraX;
            float rayY = (float) Math.sin(yaw) + (float) Math.cos(yaw) * 0.70f * cameraX;
            float distance = cast(rayX, rayY);
            depth[col] = distance;
            int wallH = (int) Math.min(1000f, VH / Math.max(0.12f, distance));
            int top = (int) (VH * 0.5f - wallH * 0.5f);
            int bottom = (int) (VH * 0.5f + wallH * 0.5f);
            float light = Math.max(0.18f, 1f - distance * 0.075f);
            if ((col / 8) % 2 == 0) light *= 0.87f;
            int red = (int) (112 * light);
            int green = (int) (90 * light);
            int blue = (int) (85 * light);
            paint.setColor(Color.rgb(red, green, blue));
            float left = col * RAY_STEP;
            c.drawRect(left, top, left + RAY_STEP + 1f, bottom, paint);
            paint.setColor(Color.argb(25, 255, 211, 170));
            c.drawRect(left, top, left + 1f, bottom, paint);
        }
        drawDemons(c);
        if (damageFlash > 0f) {
            paint.setColor(Color.argb((int) (damageFlash * 95), 220, 25, 20));
            c.drawRect(0, 0, VW, VH, paint);
        }
        // Subtle scanlines, deliberately light enough to keep the scene readable.
        paint.setColor(Color.argb(16, 0, 0, 0));
        for (int y = 0; y < VH; y += 4) c.drawRect(0, y, VW, y + 1, paint);
    }

    private void drawDemons(Canvas c) {
        List<Demon> ordered = new ArrayList<>(demons);
        Collections.sort(ordered, new Comparator<Demon>() {
            @Override public int compare(Demon a, Demon b) {
                return Float.compare(distance(b), distance(a));
            }
        });
        for (Demon d : ordered) {
            float[] cam = cameraSpace(d.x - playerX, d.y - playerY);
            if (cam[1] <= 0.2f) continue;
            float screenX = VW * 0.5f * (1f + cam[0] / cam[1]);
            if (screenX < -200 || screenX > VW + 200) continue;
            int zIndex = Math.max(0, Math.min(RAYS - 1, (int) (screenX / RAY_STEP)));
            if (cam[1] > depth[zIndex] + 0.2f) continue;
            float size = Math.min(400f, VH / cam[1] * 0.68f);
            float foot = VH * 0.5f + size * 0.48f;
            float bodyW = size * 0.46f;
            float head = size * 0.23f;
            float bob = (float) Math.sin(System.nanoTime() / 180_000_000.0 + d.x) * size * 0.018f;
            paint.setColor(Color.argb(90, 0, 0, 0));
            c.drawOval(screenX - bodyW * 0.7f, foot - size * 0.07f,
                    screenX + bodyW * 0.7f, foot + size * 0.05f, paint);
            paint.setColor(d.hp < 100 ? Color.rgb(209, 97, 67) : Color.rgb(93, 34, 43));
            c.drawRoundRect(screenX - bodyW * 0.5f, foot - size * 0.63f + bob,
                    screenX + bodyW * 0.5f, foot, size * 0.12f, size * 0.12f, paint);
            paint.setColor(Color.rgb(126, 43, 51));
            c.drawOval(screenX - head * 0.55f, foot - size * 0.91f + bob,
                    screenX + head * 0.55f, foot - size * 0.53f + bob, paint);
            Path horns = new Path();
            horns.moveTo(screenX - head * 0.42f, foot - size * 0.80f + bob);
            horns.lineTo(screenX - head * 0.70f, foot - size * 1.03f + bob);
            horns.lineTo(screenX - head * 0.08f, foot - size * 0.83f + bob);
            horns.moveTo(screenX + head * 0.42f, foot - size * 0.80f + bob);
            horns.lineTo(screenX + head * 0.70f, foot - size * 1.03f + bob);
            horns.lineTo(screenX + head * 0.08f, foot - size * 0.83f + bob);
            paint.setColor(Color.rgb(29, 21, 26));
            c.drawPath(horns, paint);
            paint.setColor(Color.rgb(255, 104, 47));
            c.drawCircle(screenX - head * 0.21f, foot - size * 0.72f + bob, Math.max(2f, size * 0.023f), paint);
            c.drawCircle(screenX + head * 0.21f, foot - size * 0.72f + bob, Math.max(2f, size * 0.023f), paint);
        }
    }

    private float cast(float rayX, float rayY) {
        int mx = (int) playerX, my = (int) playerY;
        float deltaX = Math.abs(1f / (Math.abs(rayX) < 0.0001f ? 0.0001f : rayX));
        float deltaY = Math.abs(1f / (Math.abs(rayY) < 0.0001f ? 0.0001f : rayY));
        int stepX = rayX < 0 ? -1 : 1, stepY = rayY < 0 ? -1 : 1;
        float sideX = rayX < 0 ? (playerX - mx) * deltaX : (mx + 1f - playerX) * deltaX;
        float sideY = rayY < 0 ? (playerY - my) * deltaY : (my + 1f - playerY) * deltaY;
        int side = 0;
        for (int i = 0; i < 64; i++) {
            if (sideX < sideY) { sideX += deltaX; mx += stepX; side = 0; }
            else { sideY += deltaY; my += stepY; side = 1; }
            if (mx < 0 || my < 0 || mx >= 16 || my >= 16 || MAP[my].charAt(mx) == '#') {
                float distance = side == 0 ? sideX - deltaX : sideY - deltaY;
                return Math.max(0.12f, distance);
            }
        }
        return 20f;
    }

    private float[] cameraSpace(float rx, float ry) {
        float dirX = (float) Math.cos(yaw), dirY = (float) Math.sin(yaw);
        float planeX = -dirY * 0.70f, planeY = dirX * 0.70f;
        float inv = 1f / (planeX * dirY - dirX * planeY);
        return new float[] { inv * (dirY * rx - dirX * ry), inv * (-planeY * rx + planeX * ry) };
    }

    private boolean blocked(float x, float y) {
        int mx = (int) x, my = (int) y;
        return mx < 0 || my < 0 || mx >= 16 || my >= 16 || MAP[my].charAt(mx) == '#';
    }

    private float distance(Demon d) {
        float dx = d.x - playerX, dy = d.y - playerY;
        return dx * dx + dy * dy;
    }

    private void drawTitle(Canvas c) {
        paint.setColor(Color.argb(205, 4, 7, 13));
        c.drawRect(0, 0, VW, VH, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        for (int i = 0; i < 5; i++) {
            paint.setColor(Color.argb(36 + i * 9, 210, 60, 39));
            c.drawCircle(900, 340, 90 + i * 34, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        text(c, "NERIDA DEFENSE NETWORK   /   SECTOR 09", 76, 104, 17, Color.rgb(207, 112, 78), Paint.Align.LEFT);
        text(c, "ТРОИЦА", 68, 225, 83, Color.rgb(239, 230, 210), Paint.Align.LEFT);
        text(c, "3030", 70, 330, 102, Color.rgb(216, 69, 42), Paint.Align.LEFT);
        text(c, "РАЗЛОМ ОТКРЫТ. ЭКТАВРУС ДЕРЖИТСЯ.", 76, 390, 22, Color.rgb(223, 190, 154), Paint.Align.LEFT);
        paint.setColor(Color.rgb(143, 44, 31));
        c.drawRoundRect(74, 472, 410, 542, 3, 3, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(Color.rgb(236, 139, 82));
        c.drawRoundRect(74, 472, 410, 542, 3, 3, paint);
        paint.setStyle(Paint.Style.FILL);
        text(c, "НАЧАТЬ ЗАЧИСТКУ   ▶", 242, 518, 24, Color.rgb(255, 239, 215), Paint.Align.CENTER);
        text(c, "СТИК — ДВИЖЕНИЕ     СВАЙП — ОБЗОР     FIRE — ОГОНЬ", 76, 594, 16, Color.rgb(154, 157, 160), Paint.Align.LEFT);
        text(c, "ANDROID TEST BUILD  /  0.1", 640, 687, 14, Color.rgb(116, 120, 126), Paint.Align.CENTER);
    }

    private void drawHud(Canvas c) {
        paint.setColor(Color.argb(205, 9, 12, 18));
        c.drawRoundRect(24, 22, 306, 106, 3, 3, paint);
        text(c, String.format("VITALITY   %03d", health), 42, 58, 22, Color.rgb(239, 232, 216), Paint.Align.LEFT);
        text(c, String.format("ELIMINATIONS   %02d", kills), 42, 89, 17, Color.rgb(215, 127, 89), Paint.Align.LEFT);
        text(c, String.format("WAVE %02d / 03", wave), 640, 50, 19, Color.rgb(237, 220, 192), Paint.Align.CENTER);
        // crosshair
        paint.setColor(Color.rgb(245, 233, 206));
        paint.setStrokeWidth(2f);
        c.drawLine(632, 360, 638, 360, paint); c.drawLine(642, 360, 648, 360, paint);
        c.drawLine(640, 352, 640, 358, paint); c.drawLine(640, 362, 640, 368, paint);
        // translucent thumb controls
        paint.setColor(Color.argb(85, 204, 183, 155));
        c.drawCircle(132, 588, 76, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2f);
        paint.setColor(Color.argb(130, 231, 197, 161)); c.drawCircle(132, 588, 76, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(132 + stickX * 48, 588 - stickY * 48, 28, paint);
        paint.setColor(Color.argb(185, 158, 48, 32));
        c.drawRoundRect(1080, 540, 1248, 652, 5, 5, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2f);
        paint.setColor(Color.rgb(239, 140, 85)); c.drawRoundRect(1080, 540, 1248, 652, 5, 5, paint);
        paint.setStyle(Paint.Style.FILL);
        text(c, "FIRE", 1164, 607, 27, Color.rgb(255, 239, 215), Paint.Align.CENTER);
        if (muzzleFlash > 0f) {
            paint.setColor(Color.argb((int) (muzzleFlash * 120), 255, 147, 57));
            c.drawCircle(640, 360, 18 + muzzleFlash * 22, paint);
        }
        text(c, "ECTAVRUS  /  OUTER PERIMETER", 24, 690, 14, Color.rgb(145, 148, 151), Paint.Align.LEFT);
    }

    private void drawResult(Canvas c) {
        paint.setColor(Color.argb(225, 4, 7, 12));
        c.drawRect(0, 0, VW, VH, paint);
        boolean victory = kills >= 12;
        text(c, victory ? "ЗАЧИСТКА ЗАВЕРШЕНА" : "СИГНАЛ ПОТЕРЯН", 640, 305, 47,
                Color.rgb(238, 226, 203), Paint.Align.CENTER);
        text(c, victory ? "ЭКТАВРУС УСТОЯЛ" : "ПОРТАЛ ВСЁ ЕЩЁ ОТКРЫТ", 640, 365, 24,
                Color.rgb(211, 139, 97), Paint.Align.CENTER);
        paint.setColor(Color.rgb(143, 44, 31));
        c.drawRoundRect(500, 430, 780, 500, 3, 3, paint);
        text(c, "ЕЩЁ РАЗ", 640, 475, 25, Color.rgb(255, 239, 215), Paint.Align.CENTER);
    }

    private void text(Canvas c, String value, float x, float y, float size, int color, Paint.Align align) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setColor(color);
        c.drawText(value, x, y, paint);
    }

    private float vx(float screenX) { return (screenX - offsetX) / scale; }
    private float vy(float screenY) { return (screenY - offsetY) / scale; }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        int id = event.getPointerId(index);
        float x = vx(event.getX(index)), y = vy(event.getY(index));
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (mode != 1) {
                if ((mode == 0 && x >= 55 && x <= 460 && y >= 440 && y <= 570)
                        || (mode == 2 && x >= 460 && x <= 820 && y >= 400 && y <= 530)) startRun();
                invalidate();
                return true;
            }
            if (x > 1040 && y > 510) firePointer = id;
            else if (x < VW * 0.45f && movePointer < 0) {
                movePointer = id; moveAnchorX = x; moveAnchorY = y; stickX = stickY = 0f;
            } else if (lookPointer < 0) {
                lookPointer = id; lastLookX = x;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                int pointer = event.getPointerId(i);
                float px = vx(event.getX(i)), py = vy(event.getY(i));
                if (pointer == movePointer) {
                    stickX = clamp((px - moveAnchorX) / 72f, -1f, 1f);
                    stickY = clamp((moveAnchorY - py) / 72f, -1f, 1f);
                } else if (pointer == lookPointer) {
                    yaw += (px - lastLookX) * 0.0042f;
                    lastLookX = px;
                }
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (id == movePointer) { movePointer = -1; stickX = stickY = 0f; }
            if (id == lookPointer) lookPointer = -1;
            if (id == firePointer) firePointer = -1;
            return true;
        }
        return true;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static final class Demon {
        float x, y, attack;
        int hp = 100;
        Demon(float px, float py) { x = px; y = py; }
    }
}
