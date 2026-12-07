package view.swing_assets;

import use_case.view_stats.HandResult;
import view.ViewUtils;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.List;
import java.util.Locale;

/** Read-only results for the most recent completed hands, newest first. */
public final class RecentHandsTable extends JScrollPane {
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[] {"Hand", "Result", "Net chips", "Winning category"}, 0);

    public RecentHandsTable() {
        JTable table = new JTable(rows);
        table.setDefaultEditor(Object.class, null);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        ViewUtils.setFont(table, "Figtree SemiBold", Font.PLAIN, 13, 0.018);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 4);
        Color background = new Color(24, 24, 28);
        Color border = new Color(62, 70, 86);
        table.setBackground(background);
        table.setForeground(new Color(171, 221, 255));
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                Component cell = super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                String result = (String) source.getModel().getValueAt(source.convertRowIndexToModel(row), 1);
                switch (result) {
                    case "Win":
                        cell.setForeground(new Color(113, 223, 150));
                        break;
                    case "Loss":
                        cell.setForeground(new Color(255, 130, 143));
                        break;
                    default:
                        cell.setForeground(source.getForeground());
                }
                return cell;
            }
        });
        table.setGridColor(border);
        table.getTableHeader().setBackground(new Color(34, 38, 47));
        table.getTableHeader().setForeground(Color.WHITE);
        ViewUtils.setFont(table.getTableHeader(), "Figtree SemiBold", Font.BOLD, 13, 0.018);
        setViewportView(table);
        getViewport().setBackground(background);
        var title = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(border), "Previous 10 hands");
        title.setTitleColor(Color.WHITE);
        title.setTitleFont(table.getTableHeader().getFont());
        setBorder(title);
        setBackground(background);
    }

    public void setHands(List<HandResult> hands) {
        rows.setRowCount(0);
        for (int index = 0; index < hands.size(); index++) {
            HandResult hand = hands.get(index);
            Integer net = hand.getNetChipChange();
            String result = hand.getOutcome().name().toLowerCase(Locale.ROOT);
            String category = hand.getWinningCategory() == null ? "—"
                    : hand.getWinningCategory().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            rows.addRow(new Object[] {index == 0 ? "Last hand" : (index + 1) + " hands ago",
                    Character.toUpperCase(result.charAt(0)) + result.substring(1),
                    net == null ? "—" : net > 0 ? "+" + net : net.toString(), category});
        }
        getVerticalScrollBar().setValue(0);
    }
}
