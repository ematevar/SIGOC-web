package com.sigoc.sigoc_web.modules.identidad.infrastructure.repositories;

import com.sigoc.sigoc_web.modules.identidad.infrastructure.entities.IntentoLoginEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntentoLoginJpaRepository extends JpaRepository<IntentoLoginEntity, String> {
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value="INSERT INTO intento_login(clave_login,fallos,actualizado_el) VALUES(:clave,1,UTC_TIMESTAMP()) ON DUPLICATE KEY UPDATE fallos=LEAST(fallos+1,2147483647),actualizado_el=UTC_TIMESTAMP()",nativeQuery=true)
    int incrementar(String clave);
}
