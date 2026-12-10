package com.songamongus.prototipo.drive;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Os cenários do protótipo. Cada passo vai para o registro com ✔ ou ✘ e o
 * motivo da falha, e uma falha não interrompe os passos seguintes que ainda
 * fazem sentido: o objetivo é ver exatamente o que a permissão drive.file
 * deixa cada conta fazer.
 */
public final class TestesDoDrive {

    /** Recebe cada linha do resultado. Pode ser chamado fora da thread principal. */
    public interface Registro {
        void linha(String texto);
    }

    private interface Passo<T> {
        T executar() throws Exception;
    }

    private static final String NOME_SUBPASTA_IDEIAS = "ideias";

    private final DriveRest drive;
    private final Registro registro;
    private String emailDaConta = "";

    public TestesDoDrive(DriveRest drive, Registro registro) {
        this.drive = drive;
        this.registro = registro;
    }

    /** Lê a conta conectada. Devolve o e-mail, ou null se não conseguiu. */
    public String conta() {
        JSONObject usuario = passo("Ler a conta conectada", drive::usuario);
        if (usuario == null) {
            return null;
        }
        emailDaConta = usuario.optString("emailAddress");
        registro.linha("• Conta: " + emailDaConta);
        return emailDaConta;
    }

    /**
     * Fluxo "Sou uma banda": cria a pasta e a subpasta ideias/, compartilha
     * com quem tem o link e envia uma ideia. Devolve o ID da pasta, ou null.
     */
    public String criarBanda() {
        registro.linha("\n— Criar pasta de teste —");
        String data = new SimpleDateFormat("dd-MM HH:mm", Locale.ROOT).format(new Date());
        String nome = "Song Among Us - teste " + data;

        JSONObject pasta = passo("Criar a pasta \"" + nome + "\"", () -> drive.criarPasta(nome, null));
        if (pasta == null) {
            return null;
        }
        String idPasta = pasta.optString("id");

        JSONObject ideias = passo("Criar a subpasta " + NOME_SUBPASTA_IDEIAS + "/",
                () -> drive.criarPasta(NOME_SUBPASTA_IDEIAS, idPasta));
        passo("Deixar a pasta editável para quem tem o link", () -> {
            drive.compartilharComQuemTemOLink(idPasta);
            return Boolean.TRUE;
        });
        if (ideias != null) {
            enviarIdeia(ideias.optString("id"));
        }

        registro.linha("• ID da pasta: " + idPasta);
        registro.linha("• Link: https://drive.google.com/drive/folders/" + idPasta);
        return idPasta;
    }

    /**
     * O teste principal: o que esta conta consegue ver e baixar da pasta,
     * principalmente o que foi enviado por outras contas.
     */
    public void verificarAcesso(String idPasta) {
        registro.linha("\n— Listar e baixar —");

        JSONObject pasta = passo("Ler os dados da pasta", () -> drive.arquivo(idPasta));
        if (pasta != null) {
            registro.linha("• Pasta: " + pasta.optString("name") + " (dona: " + dono(pasta) + ")");
            registro.linha("• Permissões do app na pasta: " + capacidades(pasta));
        }

        JSONArray filhos = passo("Listar o conteúdo da pasta", () -> drive.listarFilhos(idPasta));
        if (filhos == null) {
            registro.linha("Resumo: esta conta não consegue listar a pasta.");
            return;
        }
        registro.linha("• " + filhos.length() + " item(ns) visível(is) na pasta");
        String idIdeias = null;
        for (int i = 0; i < filhos.length(); i++) {
            JSONObject filho = filhos.optJSONObject(i);
            registro.linha("   " + descrever(filho));
            if (filho != null && ehPasta(filho) && NOME_SUBPASTA_IDEIAS.equals(filho.optString("name"))) {
                idIdeias = filho.optString("id");
            }
        }
        if (idIdeias == null) {
            registro.linha("Resumo: a subpasta " + NOME_SUBPASTA_IDEIAS + "/ não aparece para esta conta.");
            return;
        }

        String idSubpasta = idIdeias;
        JSONArray ideias = passo("Listar a subpasta " + NOME_SUBPASTA_IDEIAS + "/",
                () -> drive.listarFilhos(idSubpasta));
        if (ideias == null) {
            registro.linha("Resumo: esta conta vê a subpasta, mas não consegue listar o conteúdo.");
            return;
        }

        int arquivos = 0;
        int baixados = 0;
        int deOutrasContas = 0;
        int baixadosDeOutrasContas = 0;
        for (int i = 0; i < ideias.length(); i++) {
            JSONObject arquivo = ideias.optJSONObject(i);
            if (arquivo == null || ehPasta(arquivo)) {
                continue;
            }
            arquivos++;
            boolean deOutraConta = !dono(arquivo).equalsIgnoreCase(emailDaConta);
            if (deOutraConta) {
                deOutrasContas++;
            }
            String id = arquivo.optString("id");
            byte[] conteudo = passo("Baixar " + descrever(arquivo), () -> drive.baixar(id));
            if (conteudo != null) {
                baixados++;
                if (deOutraConta) {
                    baixadosDeOutrasContas++;
                }
                registro.linha("   " + conteudo.length + " bytes");
            }
        }
        registro.linha("Resumo: " + arquivos + " arquivo(s) visível(is) em " + NOME_SUBPASTA_IDEIAS
                + "/, " + baixados + " baixado(s). De outras contas: " + deOutrasContas
                + " visível(is), " + baixadosDeOutrasContas + " baixado(s).");
    }

    /** Envia uma ideia para a subpasta ideias/ de uma pasta que já existe. */
    public void enviarIdeiaParaPasta(String idPasta) {
        registro.linha("\n— Enviar áudio de teste —");
        String destino = null;
        JSONArray filhos = passo("Procurar a subpasta " + NOME_SUBPASTA_IDEIAS + "/",
                () -> drive.listarFilhos(idPasta));
        if (filhos != null) {
            for (int i = 0; i < filhos.length(); i++) {
                JSONObject filho = filhos.optJSONObject(i);
                if (filho != null && ehPasta(filho) && NOME_SUBPASTA_IDEIAS.equals(filho.optString("name"))) {
                    destino = filho.optString("id");
                }
            }
        }
        if (destino == null) {
            registro.linha("• Subpasta " + NOME_SUBPASTA_IDEIAS
                    + "/ não encontrada: tentando enviar direto para a pasta da banda");
            destino = idPasta;
        }
        enviarIdeia(destino);
    }

    /** Uma ideia é um áudio e um .json com o mesmo identificador, como na especificação. */
    private void enviarIdeia(String idDestino) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        byte[] audio = AudioDeTeste.gerarWav();
        passo("Enviar o áudio " + id + ".wav",
                () -> drive.enviarArquivo(idDestino, id + ".wav", AudioDeTeste.MIME, audio));

        JSONObject dados;
        try {
            dados = new JSONObject()
                    .put("id", id)
                    .put("titulo", "Teste de " + emailDaConta)
                    .put("autor", emailDaConta)
                    .put("instrumento", "Outro")
                    .put("duracaoMs", AudioDeTeste.DURACAO_MS)
                    .put("data", Instant.now().toString());
        } catch (JSONException e) {
            registro.linha("✘ Montar os dados da ideia: " + e.getMessage());
            return;
        }
        byte[] json = dados.toString().getBytes(StandardCharsets.UTF_8);
        passo("Enviar os dados " + id + ".json",
                () -> drive.enviarArquivo(idDestino, id + ".json", "application/json", json));
    }

    private <T> T passo(String descricao, Passo<T> passo) {
        try {
            T resultado = passo.executar();
            registro.linha("✔ " + descricao);
            return resultado;
        } catch (DriveException e) {
            registro.linha("✘ " + descricao + "\n   HTTP " + e.getCodigoHttp() + ": " + e.getMessage());
        } catch (Exception e) {
            registro.linha("✘ " + descricao + "\n   " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return null;
    }

    private static boolean ehPasta(JSONObject arquivo) {
        return DriveRest.MIME_PASTA.equals(arquivo.optString("mimeType"));
    }

    private static String dono(JSONObject arquivo) {
        JSONArray donos = arquivo.optJSONArray("owners");
        if (donos == null || donos.length() == 0) {
            return "?";
        }
        return donos.optJSONObject(0).optString("emailAddress", "?");
    }

    private static String descrever(JSONObject arquivo) {
        if (arquivo == null) {
            return "(item ilegível)";
        }
        String tipo = ehPasta(arquivo) ? "pasta" : arquivo.optString("size", "?") + " bytes";
        return arquivo.optString("name") + " [" + tipo + ", de " + dono(arquivo) + "]";
    }

    private static String capacidades(JSONObject arquivo) {
        JSONObject c = arquivo.optJSONObject("capabilities");
        if (c == null) {
            return "não informadas";
        }
        return "listar=" + c.optBoolean("canListChildren")
                + ", adicionar=" + c.optBoolean("canAddChildren")
                + ", baixar=" + c.optBoolean("canDownload")
                + ", lixeira=" + c.optBoolean("canTrash");
    }
}
