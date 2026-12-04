package com.sigoc.sigoc_web.modules.personal.domain.ports.out;

public interface CifradorBiometricoPort {

    byte[] cifrar(float[] vector);

    float[] descifrar(byte[] cifrado);
}
