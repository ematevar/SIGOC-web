package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.contracts.CompraPortContrato;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
class CompraPortContratoTest implements CompraPortContrato {
    private final ComprasConsumosTest.ComprasFake fake=new ComprasConsumosTest.ComprasFake();
    public CompraPort compras(){return fake;}
    public int numeroDetalles(){return fake.ultimosDetalles;}
}
