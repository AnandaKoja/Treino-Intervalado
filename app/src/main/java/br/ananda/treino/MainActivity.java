package br.ananda.treino;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int CLAY = 0xFFE4572E, CLAYD = 0xFFB83F1C, INK = 0xFF15161A, MUTE = 0xFF5D6170,
            LINE = 0xFFE1E3E8, CARD = 0xFFF4F5F7;

    Store st;
    LinearLayout secsBox;
    TextView tvNome, tvTotal, tvEtapa, tvTempo, tvRod, tvProx, tvDec, tvFal, tvVozAviso;
    ProgressBar pbEtapa, pbTotal;
    Button bGo;
    Spinner spTreinos;
    EditText etNome, etFim;
    boolean carregando;
    TextToSpeech tts;
    boolean ttsOk;
    MediaRecorder rec;
    String gravandoId;
    MediaPlayer mp;
    boolean iniciarAposPermissao;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable ui = new Runnable() {
        @Override
        public void run() {
            refresh();
            h.postDelayed(this, 250);
        }
    };

    abstract static class W implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int a, int b, int c) {
        }

        @Override
        public void onTextChanged(CharSequence s, int a, int b, int c) {
        }
    }

    // ---------- ciclo de vida ----------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Store(this);
        getWindow().setStatusBarColor(CLAYD);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout root = vbox();
        root.setBackgroundColor(Color.WHITE);
        sv.addView(root);
        root.addView(painel());
        root.addView(editorArea());
        setContentView(sv);
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS && tts != null) {
                int r = tts.setLanguage(new Locale("pt", "BR"));
                ttsOk = true;
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tvVozAviso.setVisibility(View.VISIBLE);
                }
            } else {
                tvVozAviso.setVisibility(View.VISIBLE);
            }
        });
        carregaCampos();
        renderEditor();
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.removeCallbacks(ui);
        h.post(ui);
    }

    @Override
    protected void onPause() {
        h.removeCallbacks(ui);
        if (rec != null) pararGravacao();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.shutdown();
            tts = null;
        }
        pararMp();
        super.onDestroy();
    }

    // ---------- cronômetro (painel de cima) ----------

    View painel() {
        LinearLayout p = vbox();
        p.setBackgroundColor(CLAY);
        p.setPadding(dp(20), dp(18), dp(20), dp(20));
        tvNome = tv(24, true, Color.WHITE);
        tvTotal = tv(15, false, 0xEEFFFFFF);
        p.addView(tvNome);
        p.addView(tvTotal);

        tvEtapa = tv(32, true, Color.WHITE);
        tvEtapa.setGravity(Gravity.CENTER);
        tvEtapa.setPadding(0, dp(18), 0, 0);
        tvTempo = tv(88, true, Color.WHITE);
        tvTempo.setGravity(Gravity.CENTER);
        tvTempo.setFontFeatureSettings("tnum");
        tvRod = tv(16, false, Color.WHITE);
        tvRod.setGravity(Gravity.CENTER);
        tvProx = tv(16, false, Color.WHITE);
        tvProx.setGravity(Gravity.CENTER);
        tvProx.setPadding(0, dp(4), 0, dp(14));
        p.addView(tvEtapa);
        p.addView(tvTempo);
        p.addView(tvRod);
        p.addView(tvProx);

        pbEtapa = barra(10);
        pbTotal = barra(6);
        p.addView(pbEtapa);
        TextView lt = tv(13, false, 0xDDFFFFFF);
        lt.setText("Treino todo");
        lt.setPadding(0, dp(10), 0, dp(4));
        p.addView(lt);
        p.addView(pbTotal);

        LinearLayout stats = hbox();
        tvDec = tv(15, false, Color.WHITE);
        tvFal = tv(15, false, Color.WHITE);
        tvFal.setGravity(Gravity.END);
        stats.addView(tvDec, new LinearLayout.LayoutParams(0, -2, 1));
        stats.addView(tvFal, new LinearLayout.LayoutParams(0, -2, 1));
        stats.setPadding(0, dp(8), 0, dp(14));
        p.addView(stats);

        LinearLayout row = hbox();
        Button bV = botaoPainel("⏮", false);
        Button bP = botaoPainel("⏭", false);
        Button bS = botaoPainel("■", false);
        bGo = botaoPainel("Iniciar", true);
        row.addView(bV, lpPainel(1));
        row.addView(bGo, lpPainel(2));
        row.addView(bP, lpPainel(1));
        row.addView(bS, lpPainel(1));
        bGo.setOnClickListener(v -> play());
        bV.setOnClickListener(v -> acao(TimerService.A_BACK));
        bP.setOnClickListener(v -> acao(TimerService.A_SKIP));
        bS.setOnClickListener(v -> acao(TimerService.A_STOP));
        p.addView(row);
        return p;
    }

    void refresh() {
        TimerService s = TimerService.inst;
        if (s != null && s.ativo && !s.plan.isEmpty()) {
            int i = Math.max(0, Math.min(s.idx, s.plan.size() - 1));
            Workout.Item it = s.plan.get(i);
            long e = s.elapsed();
            long a = s.inicio(i) * 1000L;
            long tot = s.inicio(s.plan.size()) * 1000L;
            long rest = a + it.dur * 1000L - e;
            tvNome.setText(s.nomeTreino);
            tvTotal.setText(s.paused ? "Pausado" : "Em andamento");
            tvEtapa.setText(it.nome);
            tvTempo.setText(Workout.fmt(rest));
            tvRod.setText(it.tot > 1 ? "Rodada " + it.rod + " de " + it.tot : "");
            if (i + 1 < s.plan.size()) {
                Workout.Item n = s.plan.get(i + 1);
                tvProx.setText("Depois: " + n.nome + " · " + Workout.fmt(n.dur * 1000L));
            } else {
                tvProx.setText("Última etapa");
            }
            pbEtapa.setProgress((int) Math.max(0, Math.min(1000, 1000 * (e - a) / Math.max(1, it.dur * 1000L))));
            pbTotal.setProgress((int) Math.max(0, Math.min(1000, 1000 * e / Math.max(1, tot))));
            tvDec.setText("Decorrido " + Workout.fmt(e));
            tvFal.setText("Faltam " + Workout.fmt(tot - e));
            bGo.setText(s.paused ? "Continuar" : "Pausar");
            return;
        }
        Workout w = st.cur();
        List<Workout.Item> p = w.plano();
        long tot = 0;
        for (Workout.Item x : p) tot += x.dur * 1000L;
        tvNome.setText(w.nome);
        tvTotal.setText(p.size() + " etapas · " + Workout.fmt(tot) + " no total");
        if (s != null && s.terminado) {
            tvEtapa.setText("Concluído");
            tvTempo.setText(Workout.fmt(s.inicio(s.plan.size()) * 1000L));
            tvRod.setText("Bom treino!");
            tvProx.setText("");
            pbEtapa.setProgress(1000);
            pbTotal.setProgress(1000);
        } else {
            tvEtapa.setText("Pronto");
            tvTempo.setText(p.isEmpty() ? "0:00" : Workout.fmt(p.get(0).dur * 1000L));
            tvRod.setText("");
            tvProx.setText(p.isEmpty() ? "Adicione etapas abaixo" : "Começa com: " + p.get(0).nome);
            pbEtapa.setProgress(0);
            pbTotal.setProgress(0);
        }
        tvDec.setText("Decorrido 0:00");
        tvFal.setText("Total " + Workout.fmt(tot));
        bGo.setText("Iniciar");
    }

    void play() {
        TimerService s = TimerService.inst;
        if (s != null && s.ativo) {
            acao(s.paused ? TimerService.A_RESUME : TimerService.A_PAUSE);
            return;
        }
        if (rec != null) pararGravacao();
        if (st.cur().plano().isEmpty()) {
            toast("Adicione pelo menos uma etapa com tempo");
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            iniciarAposPermissao = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        iniciar();
    }

    void iniciar() {
        try {
            Intent i = new Intent(this, TimerService.class).setAction(TimerService.A_START);
            i.putExtra("treino", st.cur().toJson().toString());
            i.putExtra("bipe", st.bipe);
            i.putExtra("conta", st.conta);
            i.putExtra("rodada", st.rodada);
            i.putExtra("vel", st.velF());
            startForegroundService(i);
        } catch (Exception e) {
            toast("Não foi possível iniciar: " + e.getMessage());
        }
    }

    void acao(String a) {
        if (TimerService.inst == null) return;
        try {
            startService(new Intent(this, TimerService.class).setAction(a));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rc, perms, res);
        if (rc == 1 && iniciarAposPermissao) {
            iniciarAposPermissao = false;
            iniciar();
        } else if (rc == 2) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
                toast("Microfone liberado. Toque em Gravar de novo.");
            } else {
                toast("Sem o microfone não dá para gravar a sua voz.");
            }
        }
    }

    // ---------- editor ----------

    View editorArea() {
        LinearLayout e = vbox();
        e.setPadding(dp(16), dp(8), dp(16), dp(48));
        e.addView(titulo("Montar treino"));

        spTreinos = new Spinner(this);
        e.addView(spTreinos, new LinearLayout.LayoutParams(-1, dp(52)));
        spTreinos.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                if (carregando || pos == st.atual) return;
                st.atual = pos;
                salvar();
                carregaCampos();
                renderEditor();
            }

            @Override
            public void onNothingSelected(AdapterView<?> a) {
            }
        });

        LinearLayout r = hbox();
        Button bNovo = botao("Novo");
        Button bDup = botao("Duplicar");
        Button bDel = botao("Excluir");
        bDel.setTextColor(CLAYD);
        r.addView(bNovo, lpb());
        r.addView(bDup, lpb());
        r.addView(bDel, lpb());
        e.addView(r);
        bNovo.setOnClickListener(v -> novo());
        bDup.setOnClickListener(v -> duplicar());
        bDel.setOnClickListener(v -> excluir());

        etNome = edit(false);
        etFim = edit(false);
        e.addView(campo("Nome do treino", etNome));
        e.addView(campo("Fala ao terminar", etFim));
        etNome.addTextChangedListener(new W() {
            @Override
            public void afterTextChanged(Editable s) {
                if (carregando) return;
                st.cur().nome = s.toString();
                salvar();
                atualizaSpinner();
            }
        });
        etFim.addTextChangedListener(new W() {
            @Override
            public void afterTextChanged(Editable s) {
                if (carregando) return;
                st.cur().fim = s.toString();
                salvar();
            }
        });

        secsBox = vbox();
        e.addView(secsBox);

        Button addSec = botao("+ Adicionar bloco");
        addSec.setOnClickListener(v -> {
            Workout.Section s = new Workout.Section();
            s.passos.add(Workout.step("Corrida", 5, 0, "Início corrida"));
            st.cur().secoes.add(s);
            salvar();
            renderEditor();
        });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, dp(52));
        al.setMargins(0, dp(14), 0, 0);
        e.addView(addSec, al);

        e.addView(titulo("Voz e avisos"));
        tvVozAviso = tv(15, false, CLAYD);
        tvVozAviso.setText("Seu celular não tem a voz em português instalada. Toque em “Configurar voz do celular” "
                + "e baixe Português (Brasil), ou grave a sua própria voz em cada etapa.");
        tvVozAviso.setVisibility(View.GONE);
        tvVozAviso.setPadding(0, 0, 0, dp(8));
        e.addView(tvVozAviso);

        CheckBox c1 = check("Bipe antes de cada aviso", st.bipe);
        c1.setOnCheckedChangeListener((c, v) -> {
            st.bipe = v;
            salvar();
        });
        CheckBox c2 = check("Bipes nos últimos 3 segundos de cada etapa", st.conta);
        c2.setOnCheckedChangeListener((c, v) -> {
            st.conta = v;
            salvar();
        });
        CheckBox c3 = check("Falar a rodada (ex.: “rodada 2 de 3”)", st.rodada);
        c3.setOnCheckedChangeListener((c, v) -> {
            st.rodada = v;
            salvar();
        });
        e.addView(c1);
        e.addView(c2);
        e.addView(c3);

        Spinner sv = new Spinner(this);
        sv.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Lenta", "Normal", "Rápida"}));
        sv.setSelection(Math.max(0, Math.min(2, st.vel)), false);
        sv.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                st.vel = pos;
                salvar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> a) {
            }
        });
        e.addView(campo("Velocidade da fala", sv));

        Button cfg = botao("Configurar voz do celular");
        cfg.setOnClickListener(v -> {
            try {
                startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
            } catch (Exception ex) {
                toast("Abra Configurações > Sistema > Idioma > Saída de texto para fala");
            }
        });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, dp(52));
        cl.setMargins(0, dp(12), 0, dp(12));
        e.addView(cfg, cl);

        TextView nota = tv(14, false, MUTE);
        nota.setText("Em cada etapa você pode tocar em “Gravar voz” e gravar o aviso com a sua própria voz: "
                + "se houver gravação, o app usa ela no lugar da voz do celular.\n\n"
                + "O treino continua com a tela bloqueada e aparece nas notificações com botões de pausar, pular e parar. "
                + "Mudanças feitas durante um treino valem a partir do próximo.");
        e.addView(nota);
        return e;
    }

    void carregaCampos() {
        carregando = true;
        etNome.setText(st.cur().nome);
        etFim.setText(st.cur().fim);
        carregando = false;
        atualizaSpinner();
    }

    void atualizaSpinner() {
        boolean antes = carregando;
        carregando = true;
        List<String> nomes = new ArrayList<>();
        for (Workout w : st.treinos) nomes.add(w.nome.trim().isEmpty() ? "Sem nome" : w.nome);
        spTreinos.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, nomes));
        spTreinos.setSelection(st.atual, false);
        carregando = antes;
    }

    void renderEditor() {
        secsBox.removeAllViews();
        final Workout w = st.cur();
        for (int si = 0; si < w.secoes.size(); si++) {
            final Workout.Section s = w.secoes.get(si);
            final int numero = si + 1;
            LinearLayout card = vbox();
            card.setBackground(round(Color.WHITE, LINE));
            card.setPadding(dp(12), dp(10), dp(12), dp(12));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.setMargins(0, dp(14), 0, 0);
            secsBox.addView(card, cl);

            LinearLayout hd = hbox();
            hd.setGravity(Gravity.CENTER_VERTICAL);
            TextView tt = tv(22, true, INK);
            tt.setText("Bloco " + numero);
            hd.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
            TextView rl = tv(15, false, MUTE);
            rl.setText("Repetir ");
            hd.addView(rl);
            EditText reps = edit(true);
            reps.setText(String.valueOf(s.reps));
            reps.addTextChangedListener(new W() {
                @Override
                public void afterTextChanged(Editable e) {
                    s.reps = Math.max(1, num(e.toString(), 1));
                    salvar();
                }
            });
            hd.addView(reps, new LinearLayout.LayoutParams(dp(60), dp(46)));
            TextView xx = tv(15, false, MUTE);
            xx.setText(" vezes");
            hd.addView(xx);
            card.addView(hd);

            for (int pi = 0; pi < s.passos.size(); pi++) {
                final Workout.Step p = s.passos.get(pi);
                View div = new View(this);
                div.setBackgroundColor(LINE);
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, dp(1));
                dl.setMargins(0, dp(12), 0, dp(2));
                card.addView(div, dl);

                LinearLayout r1 = hbox();
                EditText en = edit(false);
                en.setText(p.nome);
                en.addTextChangedListener(new W() {
                    @Override
                    public void afterTextChanged(Editable e) {
                        p.nome = e.toString();
                        salvar();
                    }
                });
                EditText em = edit(true);
                em.setText(String.valueOf(p.min));
                em.addTextChangedListener(new W() {
                    @Override
                    public void afterTextChanged(Editable e) {
                        p.min = num(e.toString(), 0);
                        salvar();
                    }
                });
                EditText es = edit(true);
                es.setText(String.valueOf(p.seg));
                es.addTextChangedListener(new W() {
                    @Override
                    public void afterTextChanged(Editable e) {
                        p.seg = Math.min(59, num(e.toString(), 0));
                        salvar();
                    }
                });
                r1.addView(campo("Etapa", en), new LinearLayout.LayoutParams(0, -2, 1));
                LinearLayout.LayoutParams sm = new LinearLayout.LayoutParams(dp(64), -2);
                sm.setMargins(dp(8), 0, 0, 0);
                r1.addView(campo("Min", em), sm);
                r1.addView(campo("Seg", es), new LinearLayout.LayoutParams(sm));
                card.addView(r1);

                EditText ef = edit(false);
                ef.setText(p.fala);
                ef.addTextChangedListener(new W() {
                    @Override
                    public void afterTextChanged(Editable e) {
                        p.fala = e.toString();
                        salvar();
                    }
                });
                card.addView(campo("Fala do aviso", ef));

                final boolean tem = Workout.arquivo(this, p.id).exists();
                LinearLayout r3 = hbox();
                r3.setPadding(0, dp(8), 0, 0);
                Button ouv = botao("▶ Ouvir");
                ouv.setOnClickListener(v -> ouvir(p));
                String tg = p.id.equals(gravandoId) ? "■ Parar" : (tem ? "● Regravar" : "● Gravar voz");
                Button gr = botao(tg);
                if (p.id.equals(gravandoId)) gr.setTextColor(CLAYD);
                gr.setOnClickListener(v -> gravar(p));
                r3.addView(ouv, lpb());
                r3.addView(gr, lpb());
                if (tem) {
                    Button ap = botao("Apagar voz");
                    ap.setOnClickListener(v -> {
                        Workout.arquivo(this, p.id).delete();
                        renderEditor();
                        toast("Gravação apagada");
                    });
                    r3.addView(ap, lpb());
                }
                Button del = botao("✕");
                del.setTextColor(CLAYD);
                del.setOnClickListener(v -> confirmar("Remover a etapa “" + p.nome + "”?", () -> {
                    s.passos.remove(p);
                    Workout.arquivo(this, p.id).delete();
                    salvar();
                    renderEditor();
                }));
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(52), dp(48));
                dlp.setMargins(dp(3), 0, 0, 0);
                r3.addView(del, dlp);
                card.addView(r3);
                if (tem) {
                    TextView g = tv(13, false, MUTE);
                    g.setText("Este aviso usa a sua gravação");
                    g.setPadding(0, dp(4), 0, 0);
                    card.addView(g);
                }
            }

            LinearLayout r4 = hbox();
            r4.setPadding(0, dp(12), 0, 0);
            Button addP = botao("+ Etapa");
            addP.setOnClickListener(v -> {
                s.passos.add(Workout.step("Caminhada", 1, 0, "Início caminhada"));
                salvar();
                renderEditor();
            });
            Button rem = botao("Remover bloco");
            rem.setTextColor(CLAYD);
            rem.setOnClickListener(v -> confirmar("Remover o Bloco " + numero + "?", () -> {
                for (Workout.Step x : s.passos) Workout.arquivo(this, x.id).delete();
                w.secoes.remove(s);
                salvar();
                renderEditor();
            }));
            r4.addView(addP, lpb());
            r4.addView(rem, lpb());
            card.addView(r4);
        }
    }

    void novo() {
        Workout w = new Workout();
        w.nome = "Novo treino";
        Workout.Section s = new Workout.Section();
        s.passos.add(Workout.step("Aquecimento", 5, 0, "Início aquecimento"));
        w.secoes.add(s);
        st.treinos.add(w);
        st.atual = st.treinos.size() - 1;
        salvar();
        carregaCampos();
        renderEditor();
    }

    void duplicar() {
        Workout o = st.cur();
        Workout c = Workout.fromJson(o.toJson());
        c.nome = o.nome + " (cópia)";
        for (Workout.Section s : c.secoes) {
            for (Workout.Step p : s.passos) {
                String velho = p.id;
                p.id = Workout.newId();
                File f = Workout.arquivo(this, velho);
                if (f.exists()) {
                    try {
                        Files.copy(f.toPath(), Workout.arquivo(this, p.id).toPath(), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        st.treinos.add(c);
        st.atual = st.treinos.size() - 1;
        salvar();
        carregaCampos();
        renderEditor();
        toast("Treino duplicado");
    }

    void excluir() {
        final Workout w = st.cur();
        confirmar("Excluir o treino “" + w.nome + "”?", () -> {
            for (Workout.Section s : w.secoes)
                for (Workout.Step p : s.passos) Workout.arquivo(this, p.id).delete();
            st.treinos.remove(w);
            if (st.treinos.isEmpty()) st.treinos.add(Workout.padrao());
            st.atual = Math.max(0, Math.min(st.atual - 1, st.treinos.size() - 1));
            salvar();
            carregaCampos();
            renderEditor();
        });
    }

    void salvar() {
        st.save();
    }

    // ---------- voz: ouvir e gravar ----------

    void ouvir(Workout.Step p) {
        pararMp();
        File f = Workout.arquivo(this, p.id);
        if (f.exists()) {
            try {
                mp = new MediaPlayer();
                mp.setDataSource(f.getAbsolutePath());
                mp.prepare();
                mp.start();
            } catch (Exception e) {
                toast("Não consegui tocar a gravação");
            }
            return;
        }
        if (!ttsOk || tts == null) {
            toast("A voz do celular ainda está carregando");
            return;
        }
        String t = p.fala.trim().isEmpty() ? p.nome : p.fala;
        tts.setSpeechRate(st.velF());
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "teste");
    }

    void gravar(Workout.Step p) {
        if (rec != null) {
            boolean mesma = p.id.equals(gravandoId);
            pararGravacao();
            if (mesma) return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        pararMp();
        File f = Workout.arquivo(this, p.id);
        try {
            rec = new MediaRecorder();
            rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            rec.setAudioSamplingRate(44100);
            rec.setAudioEncodingBitRate(96000);
            rec.setOutputFile(f.getAbsolutePath());
            rec.prepare();
            rec.start();
            gravandoId = p.id;
            toast("Gravando… fale o aviso e toque em Parar");
        } catch (Exception e) {
            if (rec != null) rec.release();
            rec = null;
            gravandoId = null;
            f.delete();
            toast("Não foi possível gravar");
        }
        renderEditor();
    }

    void pararGravacao() {
        if (rec == null) return;
        boolean ok = true;
        try {
            rec.stop();
        } catch (RuntimeException e) {
            ok = false;
        }
        rec.release();
        rec = null;
        if (!ok && gravandoId != null) Workout.arquivo(this, gravandoId).delete();
        gravandoId = null;
        toast(ok ? "Gravação salva" : "Gravação muito curta, tente de novo");
        renderEditor();
    }

    void pararMp() {
        if (mp != null) {
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
    }

    // ---------- ajudantes de interface ----------

    int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    static int num(String s, int def) {
        try {
            return Math.max(0, Integer.parseInt(s.trim()));
        } catch (Exception e) {
            return def;
        }
    }

    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout hbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    TextView tv(float size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        return t;
    }

    TextView titulo(String s) {
        TextView t = tv(26, true, INK);
        t.setText(s);
        t.setPadding(0, dp(22), 0, dp(8));
        return t;
    }

    GradientDrawable round(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), stroke);
        return g;
    }

    EditText edit(boolean numero) {
        EditText et = new EditText(this);
        et.setTextSize(16);
        et.setTextColor(INK);
        et.setSingleLine(true);
        if (numero) {
            et.setInputType(InputType.TYPE_CLASS_NUMBER);
            et.setGravity(Gravity.CENTER);
        }
        et.setBackground(round(Color.WHITE, LINE));
        et.setPadding(dp(10), 0, dp(10), 0);
        return et;
    }

    LinearLayout campo(String label, View v) {
        LinearLayout c = vbox();
        c.setPadding(0, dp(8), 0, 0);
        TextView l = tv(13, false, MUTE);
        l.setText(label);
        l.setPadding(dp(2), 0, 0, dp(2));
        c.addView(l);
        c.addView(v, new LinearLayout.LayoutParams(-1, dp(48)));
        return c;
    }

    Button botao(String t) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(INK);
        b.setBackground(round(CARD, LINE));
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(6), 0, dp(6), 0);
        return b;
    }

    Button botaoPainel(String t, boolean principal) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(20);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(principal ? CLAYD : Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(principal ? Color.WHITE : 0x33FFFFFF);
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), principal ? Color.WHITE : 0x66FFFFFF);
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    LinearLayout.LayoutParams lpPainel(float peso) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(60), peso);
        l.setMargins(dp(4), 0, dp(4), 0);
        return l;
    }

    LinearLayout.LayoutParams lpb() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(48), 1);
        l.setMargins(dp(3), dp(4), dp(3), 0);
        return l;
    }

    ProgressBar barra(int alturaDp) {
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(1000);
        pb.setProgressTintList(ColorStateList.valueOf(Color.WHITE));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
        pb.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(alturaDp)));
        return pb;
    }

    CheckBox check(String t, boolean v) {
        CheckBox c = new CheckBox(this);
        c.setText(t);
        c.setTextSize(16);
        c.setTextColor(INK);
        c.setChecked(v);
        c.setButtonTintList(ColorStateList.valueOf(CLAY));
        c.setMinHeight(dp(48));
        return c;
    }

    void confirmar(String msg, Runnable r) {
        new AlertDialog.Builder(this)
                .setMessage(msg)
                .setPositiveButton("Sim", (d, which) -> r.run())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
