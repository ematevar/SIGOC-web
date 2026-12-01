package com.sigoc.sigoc_web.fixtures;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.StockMaterialPort;
import com.sigoc.sigoc_web.domain.ports.out.*;
/** Agregacion solo del fixture; cada consumidor productivo ve su rol estrecho. */
public interface MaterialesPrueba extends CatalogoMaterialPort, StockMaterialPort {}
