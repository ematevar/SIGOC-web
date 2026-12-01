/** Resumen visual; la autorización y la integridad financiera permanecen en servidor. */
export function enlazarSaldos(ingresos,egresos){
 document.querySelectorAll('[data-saldo-obra]').forEach(info=>{
  const select=document.getElementById(info.dataset.saldoObra);
  const actualizar=()=>{
   const id=Number(select.value);
   if(!id){info.textContent='No hay obras operables disponibles.';return;}
   const total=filas=>filas.filter(f=>Number(f.idObra)===id).reduce((s,f)=>s+Number(f.monto||0),0);
   const ingreso=total(ingresos),egreso=total(egresos),saldo=ingreso-egreso;
   info.textContent=`Saldo disponible de obra: S/ ${saldo.toFixed(2)} (Ingresos: S/ ${ingreso.toFixed(2)} − Egresos: S/ ${egreso.toFixed(2)})`;
   info.className=`alert ${saldo<0?'alert-error':saldo===0?'alert-warning':'alert-info'}`;
  };
  select.addEventListener('change',actualizar);actualizar();
 });
}
