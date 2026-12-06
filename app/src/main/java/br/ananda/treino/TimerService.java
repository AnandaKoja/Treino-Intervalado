package br.ananda.treino;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Serviço em primeiro plano: conta o tempo e fala os avisos mesmo com a tela bloqueada.
 */
public class TimerService extends Service implements TextToSpeech.OnInitListener {
    public static final String A_START = "start", A_PAUSE = "pause", A_RESUME = "resume",
            A_SKIP = "skip", A_BACK = "back", A_STOP = "stop";
    static final String CH = "treino";
    static final int NID = 7;

    /** Instância atual (lida pela tela para mostrar o cronômetro). */
    public static TimerService inst;

    List<Workout.Item> plan = new ArrayList<>();
    String fim = "", nomeTreino = "";
    boolean bipe = true, conta = true, rodada = true;
    float vel = 1f;
    long t0, pausedAt;
    boolean paused, ativo, terminado;
    int idx = -1, lastBeep = -1;
    long lastNotifSec = -1;

    TextToSpeech tts;
    boolean ttsOk;
    String pendente;
    ToneGenerator tone;
    MediaPlayer mp;
    PowerManager.WakeLock wl;
    AudioManager am;
    AudioFocusRequest afr;
    NotificationManager nm;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable tick = this::tick;
    final Runnable encerra = () -> {
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    };

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        nm = getSystemService(NotificationManager.class);
        NotificationChannel c = new NotificationChannel(CH, "Treino em andamento", NotificationManager.IMPORTANCE_LOW);
        c.setShowBadge(false);
        nm.createNotificationChannel(c);
        afr = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs()).build();
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (RuntimeException e) {
            tone = null;
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "treino:timer");
        wl.setReferenceCounted(false);
        tts = new TextToSpeech(this, this);
    }

    AudioAttributes attrs() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || tts == null) return;
        int r = tts.setLanguage(new Locale("pt", "BR"));
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.getDefault());
        }
        tts.setAudioAttributes(attrs());
        tts.setSpeechRate(vel);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String u) {
            }

            @Override
            public void onDone(String u) {
                h.post(TimerService.this::soltaFoco);
            }

            @Override
            public void onError(String u) {
                h.post(TimerService.this::soltaFoco);
            }
        });
        ttsOk = true;
        if (pendente != null) {
            String p = pendente;
            pendente = null;
            falar(p);
        }
    }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        String a = in != null ? in.getAction() : null;
        if (A_START.equals(a)) {
            h.removeCallbacks(encerra);
            h.removeCallbacks(tick);
            try {
                Workout w = Workout.fromJson(new JSONObject(in.getStringExtra("treino")));
                plan = w.plano();
                fim = w.fim;
                nomeTreino = w.nome;
            } catch (Exception e) {
                plan = new ArrayList<>();
            }
            bipe = in.getBooleanExtra("bipe", true);
            conta = in.getBooleanExtra("conta", true);
            rodada = in.getBooleanExtra("rodada", true);
            vel = in.getFloatExtra("vel", 1f);
            if (tts != null && ttsOk) tts.setSpeechRate(vel);
            iniciarFg();
            if (plan.isEmpty()) {
                parar();
                return START_NOT_STICKY;
            }
            t0 = SystemClock.elapsedRealtime();
            paused = false;
            ativo = true;
            terminado = false;
            idx = -1;
            lastBeep = -1;
            lastNotifSec = -1;
            wl.acquire(4 * 60 * 60 * 1000L);
            tick();
        } else if (!ativo) {
            if (!terminado || A_STOP.equals(a)) {
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
            }
        } else if (A_PAUSE.equals(a)) {
            pausar();
        } else if (A_RESUME.equals(a)) {
            retomar();
        } else if (A_SKIP.equals(a)) {
            irPara(idx + 1);
        } else if (A_BACK.equals(a)) {
            long dentro = elapsed() - inicio(Math.max(0, idx)) * 1000L;
            irPara(dentro > 3000 ? idx : idx - 1);
        } else if (A_STOP.equals(a)) {
            parar();
        }
        return START_NOT_STICKY;
    }

    void iniciarFg() {
        Notification n = notif("Treino", "Preparando…");
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NID, n);
        }
    }

    public long elapsed() {
        return (paused ? pausedAt : SystemClock.elapsedRealtime()) - t0;
    }

    /** Segundo em que a etapa i começa. */
    public int inicio(int i) {
        int a = 0;
        for (int k = 0; k < i && k < plan.size(); k++) a += plan.get(k).dur;
        return a;
    }

    void tick() {
        if (!ativo) return;
        long e = elapsed();
        int acc = 0, i = 0;
        while (i < plan.size() && e >= (acc + plan.get(i).dur) * 1000L) {
            acc += plan.get(i).dur;
            i++;
        }
        if (i >= plan.size()) {
            terminar();
            return;
        }
        Workout.Item it = plan.get(i);
        if (i != idx) {
            idx = i;
            lastBeep = -1;
            anunciar(it);
        }
        long rest = (acc + it.dur) * 1000L - e;
        int s = (int) ((rest + 999) / 1000);
        if (!paused && conta && s >= 1 && s <= 3 && lastBeep != s && e - acc * 1000L > 500) {
            lastBeep = s;
            beep(ToneGenerator.TONE_PROP_BEEP, 150);
        }
        if (s != lastNotifSec) {
            lastNotifSec = s;
            long totalRest = inicio(plan.size()) * 1000L - e;
            String sub = (it.tot > 1 ? "Rodada " + it.rod + " de " + it.tot + " · " : "")
                    + "Faltam " + Workout.fmt(totalRest) + (paused ? " · pausado" : "");
            nm.notify(NID, notif(it.nome + " · " + Workout.fmt(rest), sub));
        }
        if (!paused) {
            h.removeCallbacks(tick);
            h.postDelayed(tick, 250);
        }
    }

    void irPara(int i) {
        i = Math.max(0, Math.min(i, plan.size()));
        long base = paused ? pausedAt : SystemClock.elapsedRealtime();
        t0 = base - inicio(i) * 1000L;
        idx = -1;
        lastNotifSec = -1;
        h.removeCallbacks(tick);
        tick();
    }

    void pausar() {
        if (paused) return;
        pausedAt = SystemClock.elapsedRealtime();
        paused = true;
        h.removeCallbacks(tick);
        lastNotifSec = -1;
        falar("Pausado");
        tick();
        if (wl.isHeld()) wl.release();
    }

    void retomar() {
        if (!paused) return;
        t0 += SystemClock.elapsedRealtime() - pausedAt;
        paused = false;
        lastNotifSec = -1;
        wl.acquire(4 * 60 * 60 * 1000L);
        falar("Retomando");
        tick();
    }

    void terminar() {
        ativo = false;
        terminado = true;
        h.removeCallbacks(tick);
        anunciarTexto(fim == null || fim.trim().isEmpty() ? "Treino concluído" : fim);
        nm.notify(NID, notif("Treino concluído", nomeTreino));
        h.postDelayed(() -> {
            if (wl.isHeld()) wl.release();
        }, 7000);
        h.postDelayed(encerra, 8000);
    }

    void parar() {
        ativo = false;
        terminado = false;
        h.removeCallbacks(tick);
        if (tts != null) tts.stop();
        pararMp();
        soltaFoco();
        if (wl.isHeld()) wl.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    // ---------- som ----------

    void anunciar(Workout.Item it) {
        final String extra = (rodada && it.tot > 1) ? "rodada " + it.rod + " de " + it.tot : null;
        final File f = Workout.arquivo(this, it.id);
        final String texto = extra == null ? it.fala : it.fala + ", " + extra;
        pegaFoco();
        long atraso = 0;
        if (bipe) {
            beep(ToneGenerator.TONE_PROP_ACK, 300);
            atraso = 450;
        }
        h.postDelayed(() -> {
            if (f.exists()) tocaArquivo(f, texto, extra);
            else falar(texto);
        }, atraso);
    }

    void anunciarTexto(String t) {
        pegaFoco();
        if (bipe) {
            beep(ToneGenerator.TONE_PROP_ACK, 300);
            h.postDelayed(() -> falar(t), 450);
        } else {
            falar(t);
        }
    }

    void tocaArquivo(File f, String seFalhar, String depois) {
        pararMp();
        try {
            final MediaPlayer m = new MediaPlayer();
            mp = m;
            m.setAudioAttributes(attrs());
            m.setDataSource(f.getAbsolutePath());
            m.setOnCompletionListener(x -> {
                x.release();
                if (mp == x) mp = null;
                if (depois != null) falar(depois);
                else soltaFoco();
            });
            m.prepare();
            m.start();
        } catch (Exception e) {
            pararMp();
            falar(seFalhar);
        }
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

    void falar(String t) {
        if (t == null || t.trim().isEmpty()) return;
        pegaFoco();
        if (!ttsOk || tts == null) {
            pendente = t;
            return;
        }
        tts.setSpeechRate(vel);
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u" + SystemClock.elapsedRealtime());
    }

    void beep(int tipo, int ms) {
        if (tone != null) {
            try {
                tone.startTone(tipo, ms);
            } catch (RuntimeException ignored) {
            }
        }
    }

    void pegaFoco() {
        try {
            am.requestAudioFocus(afr);
        } catch (Exception ignored) {
        }
    }

    void soltaFoco() {
        try {
            am.abandonAudioFocusRequest(afr);
        } catch (Exception ignored) {
        }
    }

    // ---------- notificação ----------

    Notification notif(String titulo, String texto) {
        Intent open = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setContentIntent(pi)
                .setOngoing(ativo)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        if (ativo) {
            b.addAction(acao(paused ? A_RESUME : A_PAUSE, paused ? "Continuar" : "Pausar", 1));
            b.addAction(acao(A_SKIP, "Pular", 2));
            b.addAction(acao(A_STOP, "Parar", 3));
        }
        return b.build();
    }

    Notification.Action acao(String a, String t, int rc) {
        Intent i = new Intent(this, TimerService.class).setAction(a);
        PendingIntent p = PendingIntent.getService(this, rc, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat), t, p).build();
    }

    @Override
    public void onDestroy() {
        inst = null;
        h.removeCallbacksAndMessages(null);
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        if (tone != null) tone.release();
        pararMp();
        soltaFoco();
        if (wl != null && wl.isHeld()) wl.release();
        super.onDestroy();
    }
}
