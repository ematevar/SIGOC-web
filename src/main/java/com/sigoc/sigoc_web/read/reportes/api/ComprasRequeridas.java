package com.sigoc.sigoc_web.read.reportes.api;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public record ComprasRequeridas(LocalDate fechaCorte,List<TableroGerencial.Material> materiales,BigDecimal totalSoles) {}
