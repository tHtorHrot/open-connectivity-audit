package org.openconnectivity.audit;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public class MeasurementAdapter extends BaseAdapter {
    private final Context context;
    private final List<Measurement> items;

    public MeasurementAdapter(Context context, List<Measurement> items) {
        this.context = context;
        this.items = items;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Measurement getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return items.get(position).id; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) view = LayoutInflater.from(context).inflate(R.layout.item_measurement, parent, false);
        Measurement m = getItem(position);
        ((TextView) view.findViewById(R.id.tvItemTitle)).setText(m.displayCode() + " · " + m.operator);
        ((TextView) view.findViewById(R.id.tvItemProject)).setText(m.projectCode + " · " + m.areaName);
        ((TextView) view.findViewById(R.id.tvItemSubtitle)).setText(AppUtils.networkLabel(m.networkType) + " · " + (m.band.isEmpty() ? "-" : m.band) + " · Accuracy ±" + String.format(Locale.US, "%.1f", m.accuracy) + " m");
        String signal = "CI " + (m.ci.isEmpty() ? "-" : m.ci) + " · PCI " + (m.pci == null ? "-" : m.pci) + " · RSRP " + value(m.rsrp) + " · RSRQ " + value(m.rsrq) + " · SINR " + value(m.sinr);
        ((TextView) view.findViewById(R.id.tvItemSignal)).setText(signal);
        TextView status = view.findViewById(R.id.tvItemStatus);
        boolean synced = "synced".equals(m.syncStatus);
        status.setText((synced ? "Synced" : "Pending") + " · " + m.signalClass());
        status.setTextColor(Color.parseColor(synced ? "#15803D" : "#B91C1C"));
        return view;
    }

    private String value(Double v) { return v == null ? "-" : String.format(Locale.US, "%.1f", v); }
}
