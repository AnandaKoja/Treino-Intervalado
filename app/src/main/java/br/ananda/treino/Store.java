package br.ananda.treino;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Guarda os treinos e as configurações no próprio celular. */
public class Store {
    private final SharedPreferences sp;
    public List<Workout> treinos = new ArrayList<>();
    public int atual = 0;
    public boolean bipe = true, conta = true, rodada = true;
    public int vel = 1; // 0 lenta, 1 normal, 2 rápida

    public Store(Context c) {
        sp = c.getSharedPreferences("treino", Context.MODE_PRIVATE);
        try {
            JSONObject o = new JSONObject(sp.getString("dados", "{}"));
            JSONArray a = o.optJSONArray("treinos");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject t = a.optJSONObject(i);
                    if (t != null) treinos.add(Workout.fromJson(t));
                }
            }
            atual = o.optInt("atual", 0);
            bipe = o.optBoolean("bipe", true);
            conta = o.optBoolean("conta", true);
            rodada = o.optBoolean("rodada", true);
            vel = o.optInt("vel", 1);
        } catch (Exception ignored) {
        }
        if (treinos.isEmpty()) treinos.add(Workout.padrao());
        atual = Math.max(0, Math.min(atual, treinos.size() - 1));
    }

    public Workout cur() {
        return treinos.get(atual);
    }

    public float velF() {
        return vel == 0 ? 0.8f : vel == 2 ? 1.25f : 1f;
    }

    public void save() {
        try {
            JSONObject o = new JSONObject();
            JSONArray a = new JSONArray();
            for (Workout w : treinos) a.put(w.toJson());
            o.put("treinos", a);
            o.put("atual", atual);
            o.put("bipe", bipe);
            o.put("conta", conta);
            o.put("rodada", rodada);
            o.put("vel", vel);
            sp.edit().putString("dados", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}
