# Delta de concurrencia previo a migrar planilla

`GestionarAsistencia` consulta `estaEnPeriodoCerrado` sin bloquear Obra. Si se pausa despues de recibir false, otro comando puede cerrar y confirmar el periodo; al continuar, la asistencia se registra dentro del periodo cerrado. `GestionarPlanilla` y `GestionarAsistencia` aun conservan su codigo de FASE-0 al agregar esta caracterizacion.

La prueba MySQL `caracterizaCarreraPreviaDeAsistenciaConsultadaAntesDelCierre` controla ese intercalado con latches sobre la guarda real, sin reemplazar el resultado SQL: cierre por 200.00 y dos egresos, seguido de una tercera asistencia que no forma parte del cierre. Esto documenta una carrera existente, no certifica congelacion concurrente del periodo.

PR-1.07 preserva los locks y la semantica actuales. No corrige incidentalmente esta carrera al cambiar el escritor financiero. Requiere una correccion de concurrencia separada y su aceptacion; G3 de FASE-1 se informa con este delta explicito, segun el plan. Dos cierres concurrentes del mismo periodo se verifican por separado: solo uno debe confirmar.
