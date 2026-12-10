package com.songamongus.prototipo.drive;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

/**
 * Gera um WAV curto (um tom simples) para enviar ao Drive sem precisar gravar
 * pelo microfone. Cada chamada usa uma nota diferente, para distinguir os envios.
 */
public final class AudioDeTeste {

    public static final String MIME = "audio/wav";
    public static final int DURACAO_MS = 2000;

    private static final int TAXA_AMOSTRAGEM = 22_050;
    private static final double[] NOTAS_HZ = {220.0, 246.94, 261.63, 293.66, 329.63, 349.23, 392.0};

    private AudioDeTeste() {
    }

    public static byte[] gerarWav() {
        double frequencia = NOTAS_HZ[new Random().nextInt(NOTAS_HZ.length)];
        int amostras = TAXA_AMOSTRAGEM * DURACAO_MS / 1000;
        int bytesDeDados = amostras * 2;

        ByteBuffer wav = ByteBuffer.allocate(44 + bytesDeDados).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes()).putInt(36 + bytesDeDados).put("WAVE".getBytes());
        wav.put("fmt ".getBytes()).putInt(16)
                .putShort((short) 1)                  // PCM
                .putShort((short) 1)                  // mono
                .putInt(TAXA_AMOSTRAGEM)
                .putInt(TAXA_AMOSTRAGEM * 2)          // bytes por segundo
                .putShort((short) 2)                  // bytes por amostra
                .putShort((short) 16);                // bits por amostra
        wav.put("data".getBytes()).putInt(bytesDeDados);

        for (int i = 0; i < amostras; i++) {
            double t = (double) i / TAXA_AMOSTRAGEM;
            double envelope = Math.min(1.0, Math.min(i, amostras - i) / (TAXA_AMOSTRAGEM * 0.05));
            double valor = Math.sin(2 * Math.PI * frequencia * t) * envelope * 0.4;
            wav.putShort((short) (valor * Short.MAX_VALUE));
        }
        return wav.array();
    }
}
