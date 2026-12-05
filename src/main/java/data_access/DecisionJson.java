package data_access;

import entity.ActionType;
import entity.PlayerDecision;
import entity.Stage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Versioned by the profile CSV header. An empty cell means no recorded decisions. */
final class DecisionJson {
    private DecisionJson() { }

    static String encode(List<PlayerDecision> decisions) {
        if (decisions.isEmpty()) { return ""; }
        JSONArray rows = new JSONArray();
        for (PlayerDecision d : decisions) {
            JSONObject row = new JSONObject().put("street", d.street.name()).put("action", d.action.name())
                    .put("holeCards", d.holeCards).put("board", d.board).put("opponents", d.opponents)
                    .put("stack", d.stack).put("toCall", d.toCall).put("priorAggressions", d.priorAggressions)
                    .put("lastRaiseIncrement", d.lastRaiseIncrement).put("canRaise", d.canRaise)
                    .put("raiseTo", d.raiseTo);
            if (d.winProbability != null) { row.put("winProbability", d.winProbability); }
            rows.put(row);
        }
        return rows.toString();
    }

    static List<PlayerDecision> decode(String cell) throws IOException {
        List<PlayerDecision> decisions = new ArrayList<>();
        if (cell.isEmpty()) { return decisions; }
        try {
            JSONArray rows = new JSONArray(cell);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.getJSONObject(i);
                decisions.add(new PlayerDecision(Stage.valueOf(r.getString("street")),
                        ActionType.valueOf(r.getString("action")), r.getString("holeCards"), r.getString("board"),
                        r.getInt("opponents"), r.getInt("stack"), r.getInt("toCall"),
                        r.getInt("priorAggressions"), r.getInt("lastRaiseIncrement"), r.getBoolean("canRaise"),
                        r.getInt("raiseTo"), r.has("winProbability") ? r.getDouble("winProbability") : null));
            }
        } catch (JSONException | IllegalArgumentException malformed) {
            throw new IOException("Invalid player decision in profile history", malformed);
        }
        return decisions;
    }
}
