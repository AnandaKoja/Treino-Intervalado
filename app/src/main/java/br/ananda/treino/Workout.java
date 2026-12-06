package br.ananda.treino;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Modelo do treino: blocos (que se repetem) com etapas (nome, tempo, fala). */
public class Workout {

    public static class Step {
        public String id = "", nome = "", fala = "";
        public int min, seg;

        public int dur() {
            return Math.max(0, min) * 60 + Math.max(0, seg);
        }
    }

    public static class Section {
        public int reps = 1;
        public List<Step> passos = new ArrayList<>();
    }

    /** Uma etapa já "desenrolada" na sequência do treino. */
    public static class Item {
        public String id, nome, fala;
        public int dur, rod, tot;
    }

    public String nome = "Novo treino";
    public String fim = "Treino concluído. Parabéns!";
    public List<Section> secoes = new ArrayList<>();

    private static final Random RND = new Random();

    public static String newId() {
        return Long.toString(System.currentTimeMillis(), 36) + Integer.toString(RND.nextInt(1 << 20), 36);
    }

    public static Step step(String n, int m, int s, String f) {
        Step x = new Step();
        x.id = newId();
        x.nome = n;
        x.min = m;
        x.seg = s;
        x.fala = f;
        return x;
    }

    public static Workout padrao() {
        Workout w = new Workout();
        w.nome = "Corrida 8+1 ×3";
        Section a = new Section();
        a.passos.add(step("Aquecimento", 5, 0, "Início aquecimento"));
        Section b = new Section();
        b.reps = 3;
        b.passos.add(step("Corrida", 8, 0, "Início corrida"));
        b.passos.add(step("Caminhada", 1, 0, "Início caminhada"));
        Section c = new Section();
        c.passos.add(step("Desaquecimento", 5, 0, "Início desaquecimento"));
        w.secoes.add(a);
        w.secoes.add(b);
        w.secoes.add(c);
        return w;
    }

    public List<Item> plano() {
        List<Item> out = new ArrayList<>();
        for (Section s : secoes) {
            int r = Math.max(1, s.reps);
            for (int k = 1; k <= r; k++) {
                for (Step p : s.passos) {
                    int d = p.dur();
                    if (d <= 0) continue;
                    Item it = new Item();
                    it.id = p.id;
                    it.nome = p.nome.trim().isEmpty() ? "Etapa" : p.nome.trim();
                    it.fala = p.fala.trim().isEmpty() ? it.nome : p.fala.trim();
                    it.dur = d;
                    it.rod = k;
                    it.tot = r;
                    out.add(it);
                }
            }
        }
        return out;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("nome", nome);
            o.put("fim", fim);
            JSONArray sa = new JSONArray();
            for (Section s : secoes) {
                JSONObject so = new JSONObject();
                so.put("reps", s.reps);
                JSONArray pa = new JSONArray();
                for (Step p : s.passos) {
                    JSONObject po = new JSONObject();
                    po.put("id", p.id);
                    po.put("nome", p.nome);
                    po.put("fala", p.fala);
                    po.put("min", p.min);
                    po.put("seg", p.seg);
                    pa.put(po);
                }
                so.put("passos", pa);
                sa.put(so);
            }
            o.put("secoes", sa);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Workout fromJson(JSONObject o) {
        Workout w = new Workout();
        w.nome = o.optString("nome", w.nome);
        w.fim = o.optString("fim", w.fim);
        JSONArray sa = o.optJSONArray("secoes");
        if (sa != null) {
            for (int i = 0; i < sa.length(); i++) {
                JSONObject so = sa.optJSONObject(i);
                if (so == null) continue;
                Section s = new Section();
                s.reps = Math.max(1, so.optInt("reps", 1));
                JSONArray pa = so.optJSONArray("passos");
                if (pa != null) {
                    for (int j = 0; j < pa.length(); j++) {
                        JSONObject po = pa.optJSONObject(j);
                        if (po == null) continue;
                        Step p = new Step();
                        p.id = po.optString("id", "");
                        if (p.id.isEmpty()) p.id = newId();
                        p.nome = po.optString("nome", "");
                        p.fala = po.optString("fala", "");
                        p.min = Math.max(0, po.optInt("min", 0));
                        p.seg = Math.max(0, po.optInt("seg", 0));
                        s.passos.add(p);
                    }
                }
                w.secoes.add(s);
            }
        }
        return w;
    }

    /** Formata milissegundos como m:ss (arredondando para cima). */
    public static String fmt(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }

    /** Arquivo da gravação de voz de uma etapa. */
    public static File arquivo(Context c, String id) {
        return new File(c.getFilesDir(), "voz_" + id + ".m4a");
    }
}
