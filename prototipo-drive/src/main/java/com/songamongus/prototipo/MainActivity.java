package com.songamongus.prototipo;

import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.songamongus.prototipo.drive.DriveRest;
import com.songamongus.prototipo.drive.TestesDoDrive;

import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tela única do protótipo. Pede só a permissão drive.file e roda os
 * cenários de {@link TestesDoDrive}, mostrando cada passo no resultado.
 */
public class MainActivity extends AppCompatActivity {

    private static final Scope ESCOPO_DRIVE_FILE =
            new Scope("https://www.googleapis.com/auth/drive.file");

    private static final Pattern ID_EM_LINK_DE_PASTA = Pattern.compile("folders/([A-Za-z0-9_-]+)");
    private static final Pattern ID_EM_PARAMETRO = Pattern.compile("[?&]id=([A-Za-z0-9_-]+)");
    private static final Pattern ID_SOLTO = Pattern.compile("[A-Za-z0-9_-]{10,}");

    /** Um cenário que roda fora da thread principal, já com a conta autorizada. */
    private interface TarefaDoDrive {
        void executar(TestesDoDrive testes);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final StringBuilder registro = new StringBuilder();

    private ActivityResultLauncher<IntentSenderRequest> autorizacaoLauncher;
    private TarefaDoDrive tarefaAguardandoAutorizacao;

    private LinearProgressIndicator progresso;
    private TextView txtConta;
    private TextView txtRegistro;
    private TextInputEditText edtPasta;
    private Button[] botoesDoDrive;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        View raiz = findViewById(R.id.raiz);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets margens = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(margens.left, margens.top, margens.right, margens.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        progresso = findViewById(R.id.progresso);
        txtConta = findViewById(R.id.txtConta);
        txtRegistro = findViewById(R.id.txtRegistro);
        edtPasta = findViewById(R.id.edtPasta);

        autorizacaoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                this::aoVoltarDaAutorizacao);

        Button btnConectar = findViewById(R.id.btnConectar);
        Button btnCriarPasta = findViewById(R.id.btnCriarPasta);
        Button btnListar = findViewById(R.id.btnListar);
        Button btnEnviar = findViewById(R.id.btnEnviar);
        botoesDoDrive = new Button[]{btnConectar, btnCriarPasta, btnListar, btnEnviar};

        btnConectar.setOnClickListener(v -> executarNoDrive(testes -> { }));

        btnCriarPasta.setOnClickListener(v -> executarNoDrive(testes -> {
            String idPasta = testes.criarBanda();
            if (idPasta != null) {
                runOnUiThread(() -> edtPasta.setText(idPasta));
            }
        }));

        btnListar.setOnClickListener(v -> {
            String idPasta = lerIdDaPasta();
            if (idPasta != null) {
                executarNoDrive(testes -> testes.verificarAcesso(idPasta));
            }
        });

        btnEnviar.setOnClickListener(v -> {
            String idPasta = lerIdDaPasta();
            if (idPasta != null) {
                executarNoDrive(testes -> testes.enviarIdeiaParaPasta(idPasta));
            }
        });

        findViewById(R.id.btnMandarId).setOnClickListener(v -> mandarIdDaPasta());
        findViewById(R.id.btnCopiar).setOnClickListener(v -> copiarRegistro());
        findViewById(R.id.btnLimpar).setOnClickListener(v -> {
            registro.setLength(0);
            txtRegistro.setText(R.string.log_vazio);
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    /**
     * Pede a permissão drive.file antes de cada cenário. Se a conta já autorizou,
     * o Google devolve um token na hora; senão, abre a tela de escolha de conta
     * e consentimento, e o cenário roda quando a pessoa volta.
     */
    private void executarNoDrive(TarefaDoDrive tarefa) {
        ocupado(true);
        AuthorizationRequest pedido = AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(ESCOPO_DRIVE_FILE))
                .build();
        Identity.getAuthorizationClient(this)
                .authorize(pedido)
                .addOnSuccessListener(resultado -> {
                    if (resultado.hasResolution()) {
                        PendingIntent telaDoGoogle = resultado.getPendingIntent();
                        if (telaDoGoogle == null) {
                            registrar("✘ Autorização: o Google não devolveu a tela de consentimento");
                            ocupado(false);
                            return;
                        }
                        tarefaAguardandoAutorizacao = tarefa;
                        autorizacaoLauncher.launch(
                                new IntentSenderRequest.Builder(telaDoGoogle.getIntentSender()).build());
                    } else {
                        rodar(tarefa, resultado.getAccessToken());
                    }
                })
                .addOnFailureListener(erro -> {
                    registrar("✘ Autorização falhou: " + erro.getMessage());
                    ocupado(false);
                });
    }

    private void aoVoltarDaAutorizacao(ActivityResult resultado) {
        TarefaDoDrive tarefa = tarefaAguardandoAutorizacao;
        tarefaAguardandoAutorizacao = null;
        if (resultado.getResultCode() != RESULT_OK || tarefa == null) {
            registrar("✘ Autorização cancelada");
            ocupado(false);
            return;
        }
        try {
            AuthorizationResult autorizacao = Identity.getAuthorizationClient(this)
                    .getAuthorizationResultFromIntent(resultado.getData());
            rodar(tarefa, autorizacao.getAccessToken());
        } catch (ApiException e) {
            registrar("✘ Autorização falhou: código " + e.getStatusCode() + ", " + e.getMessage());
            ocupado(false);
        }
    }

    private void rodar(TarefaDoDrive tarefa, String tokenDeAcesso) {
        if (tokenDeAcesso == null) {
            registrar("✘ Autorização: o Google não devolveu o token de acesso");
            ocupado(false);
            return;
        }
        executor.execute(() -> {
            try {
                TestesDoDrive testes = new TestesDoDrive(new DriveRest(tokenDeAcesso), this::registrar);
                String email = testes.conta();
                runOnUiThread(() -> txtConta.setText(email != null
                        ? getString(R.string.conectado_como, email)
                        : getString(R.string.nao_conectado)));
                if (email != null) {
                    tarefa.executar(testes);
                }
            } catch (RuntimeException e) {
                registrar("✘ Erro inesperado: " + e);
            } finally {
                runOnUiThread(() -> ocupado(false));
            }
        });
    }

    /** Aceita o ID puro ou um link de pasta do Drive. */
    private String lerIdDaPasta() {
        Editable texto = edtPasta.getText();
        String valor = texto == null ? "" : texto.toString().trim();
        for (Pattern padrao : new Pattern[]{ID_EM_LINK_DE_PASTA, ID_EM_PARAMETRO}) {
            Matcher m = padrao.matcher(valor);
            if (m.find()) {
                return m.group(1);
            }
        }
        if (ID_SOLTO.matcher(valor).matches()) {
            return valor;
        }
        Toast.makeText(this, R.string.informe_pasta, Toast.LENGTH_SHORT).show();
        return null;
    }

    /** Simula o convite: manda o ID pelo menu Compartilhar (WhatsApp, e-mail...). */
    private void mandarIdDaPasta() {
        String idPasta = lerIdDaPasta();
        if (idPasta == null) {
            return;
        }
        Intent envio = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Pasta de teste do Song Among Us: " + idPasta);
        startActivity(Intent.createChooser(envio, getString(R.string.mandar_id_titulo)));
    }

    private void copiarRegistro() {
        ClipboardManager area = getSystemService(ClipboardManager.class);
        area.setPrimaryClip(ClipData.newPlainText("Resultado do protótipo", registro.toString()));
        Toast.makeText(this, R.string.resultado_copiado, Toast.LENGTH_SHORT).show();
    }

    /** Pode ser chamado de qualquer thread. */
    private void registrar(String linha) {
        runOnUiThread(() -> {
            if (registro.length() > 0) {
                registro.append('\n');
            }
            registro.append(linha.startsWith("\n") && registro.length() == 0 ? linha.substring(1) : linha);
            txtRegistro.setText(registro);
        });
    }

    private void ocupado(boolean ocupado) {
        progresso.setVisibility(ocupado ? View.VISIBLE : View.INVISIBLE);
        for (Button botao : botoesDoDrive) {
            botao.setEnabled(!ocupado);
        }
    }
}
