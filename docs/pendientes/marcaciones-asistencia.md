# Marcaciones de asistencia: siguiente cambio

Estado: diferido por decisión del usuario durante el cierre de seguridad.
No forma parte de la funcionalidad implementada en esta entrega.

La jornada de asistencia mantiene una identidad por trabajador, obra y fecha.
Una entrada, una salida a refrigerio, un regreso y una salida final son cuatro
marcaciones de esa jornada; no son cuatro asistencias que deban pagar cuatro
jornales. La unicidad condicional vigente protege la jornada activa y permite
conservar varias bajas históricas.

## Modelo propuesto

Personal será propietario de una tabla hija `asistencia_marcacion`, con clave
propia, FK a la jornada, instante, tipo ENTRADA/SALIDA y datos de autoría. El
motivo de una pausa puede registrarse cuando el proceso lo requiera. No se
guardarán horas concatenadas ni listas separadas por comas en una columna.

La primera entrada y la última salida podrán presentarse como resumen, pero
el detalle será la fuente de verdad de los intervalos. El cálculo de horas
sumará pares entrada/salida: 08:00–12:00 y 13:00–17:00 equivalen a ocho horas.
La planilla contará jornadas, no filas de marcaciones.

## Criterios antes de implementarlo

- Definir turnos que cruzan medianoche y correcciones de marcas históricas.
- Serializar la secuencia de una jornada para impedir dos entradas abiertas
  simultáneas o una salida sin entrada.
- Mantener la guarda del cierre de planilla: una marcación no puede alterar
  una jornada de un periodo cerrado sin un proceso de rectificación auditable.
- Importar las horas antiguas como evidencia legada; no inventar pausas que
  nunca se registraron.
- Añadir consulta y registro de marcaciones, con los permisos de asistencia,
  y un detalle visible desde la jornada en la interfaz.
- Probar refrigerio, varios reingresos, marcas simultáneas, cálculo de horas,
  acceso denegado y ausencia de duplicación de jornales.

La tabla, los endpoints y la interfaz anteriores son una propuesta pendiente;
el sistema actual conserva una hora de entrada y una de salida.
