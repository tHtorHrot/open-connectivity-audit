package org.openconnectivity.audit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class PointMapView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Measurement> points = new ArrayList<>();

    public PointMapView(Context context, AttributeSet attrs) { super(context, attrs); }

    public void setPoints(List<Measurement> data) {
        points = data == null ? new ArrayList<>() : data;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        paint.setColor(Color.rgb(226, 232, 240));
        paint.setStrokeWidth(1f);
        for (int i = 1; i < 5; i++) {
            canvas.drawLine(width * i / 5f, 0, width * i / 5f, height, paint);
            canvas.drawLine(0, height * i / 5f, width, height * i / 5f, paint);
        }
        if (points.isEmpty()) {
            paint.setColor(Color.DKGRAY);
            paint.setTextSize(36f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("No points", width / 2f, height / 2f, paint);
            return;
        }

        double minLat = points.get(0).latitude, maxLat = points.get(0).latitude;
        double minLon = points.get(0).longitude, maxLon = points.get(0).longitude;
        for (Measurement m : points) {
            minLat = Math.min(minLat, m.latitude); maxLat = Math.max(maxLat, m.latitude);
            minLon = Math.min(minLon, m.longitude); maxLon = Math.max(maxLon, m.longitude);
        }
        if (Math.abs(maxLat - minLat) < 0.000001) { maxLat += 0.0005; minLat -= 0.0005; }
        if (Math.abs(maxLon - minLon) < 0.000001) { maxLon += 0.0005; minLon -= 0.0005; }
        float margin = 38f;
        RectF area = new RectF(margin, margin, width - margin, height - margin);

        for (Measurement m : points) {
            float x = (float) (area.left + (m.longitude - minLon) / (maxLon - minLon) * area.width());
            float y = (float) (area.bottom - (m.latitude - minLat) / (maxLat - minLat) * area.height());
            paint.setColor(colorFor(m));
            canvas.drawCircle(x, y, 11f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, 11f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private int colorFor(Measurement m) {
        if (AppUtils.noService(m.networkType) || m.rsrp == null) return Color.GRAY;
        if (m.rsrp >= -90) return Color.rgb(21, 128, 61);
        if (m.rsrp >= -100) return Color.rgb(245, 158, 11);
        return Color.rgb(185, 28, 28);
    }
}
