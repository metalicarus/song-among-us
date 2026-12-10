package com.songamongus.prototipo.drive;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Cliente mínimo da API REST do Google Drive v3, só com o que o protótipo usa.
 * Cada chamada é bloqueante: rode fora da thread principal.
 */
public final class DriveRest {

    public static final String MIME_PASTA = "application/vnd.google-apps.folder";

    private static final String API = "https://www.googleapis.com/drive/v3";
    private static final String API_UPLOAD = "https://www.googleapis.com/upload/drive/v3";
    private static final String CAMPOS_ARQUIVO =
            "id,name,mimeType,size,createdTime,owners(emailAddress),"
                    + "capabilities(canAddChildren,canListChildren,canDownload,canTrash)";
    private static final int TIMEOUT_MS = 30_000;

    private final String tokenDeAcesso;

    public DriveRest(String tokenDeAcesso) {
        this.tokenDeAcesso = tokenDeAcesso;
    }

    /** Nome e e-mail da conta conectada. */
    public JSONObject usuario() throws IOException, DriveException, JSONException {
        String url = API + "/about?fields=" + codificar("user(displayName,emailAddress)");
        return lerJson(requisitar("GET", url, null, null)).getJSONObject("user");
    }

    public JSONObject criarPasta(String nome, String idPastaPai)
            throws IOException, DriveException, JSONException {
        JSONObject metadados = new JSONObject()
                .put("name", nome)
                .put("mimeType", MIME_PASTA);
        if (idPastaPai != null) {
            metadados.put("parents", new JSONArray().put(idPastaPai));
        }
        String url = API + "/files?fields=" + codificar(CAMPOS_ARQUIVO);
        return lerJson(requisitar("POST", url, "application/json; charset=UTF-8",
                metadados.toString().getBytes(StandardCharsets.UTF_8)));
    }

    /** Deixa o arquivo ou pasta como "qualquer pessoa com o link pode editar". */
    public void compartilharComQuemTemOLink(String idArquivo)
            throws IOException, DriveException, JSONException {
        JSONObject permissao = new JSONObject()
                .put("type", "anyone")
                .put("role", "writer");
        String url = API + "/files/" + idArquivo + "/permissions";
        requisitar("POST", url, "application/json; charset=UTF-8",
                permissao.toString().getBytes(StandardCharsets.UTF_8));
    }

    public JSONObject arquivo(String idArquivo) throws IOException, DriveException, JSONException {
        String url = API + "/files/" + idArquivo + "?fields=" + codificar(CAMPOS_ARQUIVO);
        return lerJson(requisitar("GET", url, null, null));
    }

    /** Filhos diretos de uma pasta, fora da lixeira. Lê só a primeira página (até 1000). */
    public JSONArray listarFilhos(String idPasta) throws IOException, DriveException, JSONException {
        String consulta = "'" + idPasta + "' in parents and trashed = false";
        String url = API + "/files?pageSize=1000&orderBy=createdTime"
                + "&q=" + codificar(consulta)
                + "&fields=" + codificar("files(" + CAMPOS_ARQUIVO + ")");
        JSONObject resposta = lerJson(requisitar("GET", url, null, null));
        return resposta.optJSONArray("files") != null ? resposta.getJSONArray("files") : new JSONArray();
    }

    public byte[] baixar(String idArquivo) throws IOException, DriveException {
        return requisitar("GET", API + "/files/" + idArquivo + "?alt=media", null, null);
    }

    /** Envio simples (multipart): metadados e conteúdo numa requisição só. */
    public JSONObject enviarArquivo(String idPastaPai, String nome, String mime, byte[] conteudo)
            throws IOException, DriveException, JSONException {
        JSONObject metadados = new JSONObject()
                .put("name", nome)
                .put("parents", new JSONArray().put(idPastaPai));

        String fronteira = "fronteira-" + UUID.randomUUID();
        ByteArrayOutputStream corpo = new ByteArrayOutputStream();
        escrever(corpo, "--" + fronteira + "\r\n"
                + "Content-Type: application/json; charset=UTF-8\r\n\r\n"
                + metadados + "\r\n"
                + "--" + fronteira + "\r\n"
                + "Content-Type: " + mime + "\r\n\r\n");
        corpo.write(conteudo);
        escrever(corpo, "\r\n--" + fronteira + "--\r\n");

        String url = API_UPLOAD + "/files?uploadType=multipart&fields=" + codificar(CAMPOS_ARQUIVO);
        return lerJson(requisitar("POST", url, "multipart/related; boundary=" + fronteira,
                corpo.toByteArray()));
    }

    private byte[] requisitar(String metodo, String url, String tipoConteudo, byte[] corpo)
            throws IOException, DriveException {
        HttpURLConnection conexao = (HttpURLConnection) new URL(url).openConnection();
        try {
            conexao.setRequestMethod(metodo);
            conexao.setConnectTimeout(TIMEOUT_MS);
            conexao.setReadTimeout(TIMEOUT_MS);
            conexao.setRequestProperty("Authorization", "Bearer " + tokenDeAcesso);
            if (corpo != null) {
                conexao.setDoOutput(true);
                conexao.setRequestProperty("Content-Type", tipoConteudo);
                conexao.setFixedLengthStreamingMode(corpo.length);
                try (OutputStream saida = conexao.getOutputStream()) {
                    saida.write(corpo);
                }
            }

            int codigo = conexao.getResponseCode();
            if (codigo >= 400) {
                throw new DriveException(codigo, mensagemDeErro(conexao.getErrorStream()));
            }
            try (InputStream entrada = conexao.getInputStream()) {
                return lerTudo(entrada);
            }
        } finally {
            conexao.disconnect();
        }
    }

    private static String mensagemDeErro(InputStream entrada) {
        if (entrada == null) {
            return "sem detalhes";
        }
        try (InputStream in = entrada) {
            String texto = new String(lerTudo(in), StandardCharsets.UTF_8);
            try {
                return new JSONObject(texto).getJSONObject("error").getString("message");
            } catch (JSONException e) {
                return texto;
            }
        } catch (IOException e) {
            return "sem detalhes";
        }
    }

    private static JSONObject lerJson(byte[] bytes) throws JSONException {
        return new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    }

    private static byte[] lerTudo(InputStream entrada) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] bloco = new byte[16 * 1024];
        int lidos;
        while ((lidos = entrada.read(bloco)) != -1) {
            saida.write(bloco, 0, lidos);
        }
        return saida.toByteArray();
    }

    private static void escrever(ByteArrayOutputStream saida, String texto) throws IOException {
        saida.write(texto.getBytes(StandardCharsets.UTF_8));
    }

    private static String codificar(String valor) {
        try {
            return URLEncoder.encode(valor, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
