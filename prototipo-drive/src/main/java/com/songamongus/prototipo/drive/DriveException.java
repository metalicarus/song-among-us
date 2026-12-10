package com.songamongus.prototipo.drive;

/** Erro devolvido pela API do Drive, com o código HTTP e a mensagem do Google. */
public class DriveException extends Exception {

    private final int codigoHttp;

    public DriveException(int codigoHttp, String mensagem) {
        super(mensagem);
        this.codigoHttp = codigoHttp;
    }

    public int getCodigoHttp() {
        return codigoHttp;
    }
}
