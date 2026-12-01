/** Unica autoridad de id, etiqueta, roles y renderer de navegacion. */
export function crearRegistro(renderizadores){
const modulos = [
    { id: 'INICIO', render: renderizadores.INICIO, label: 'Panel Principal', roles: ['ADMIN', 'GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'OBRAS', render: renderizadores.OBRAS, label: 'Obras', roles: ['GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'PARTIDAS', render: renderizadores.PARTIDAS, label: 'Partidas y Presupuesto', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'AVANCES', render: renderizadores.AVANCES, label: 'Avances Físicos', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'MATERIALES', render: renderizadores.MATERIALES, label: 'Materiales y Stock', roles: ['GERENTE', 'ALMACENERO', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PROVEEDORES', render: renderizadores.PROVEEDORES, label: 'Proveedores', roles: ['GERENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'COMPRAS', render: renderizadores.COMPRAS, label: 'Compras de Materiales', roles: ['GERENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'CONSUMOS', render: renderizadores.CONSUMOS, label: 'Consumo de Materiales', roles: ['GERENTE', 'RESIDENTE', 'ALMACENERO', 'CONTADOR'] },
    { id: 'PERSONAL', render: renderizadores.PERSONAL, label: 'Personal', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'ASISTENCIA', render: renderizadores.ASISTENCIA, label: 'Asistencia', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PRODUCCION', render: renderizadores.PRODUCCION, label: 'Producción Diaria', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'FINANZAS', render: renderizadores.FINANZAS, label: 'Finanzas y Planillas', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'CLIENTES', render: renderizadores.CLIENTES, label: 'Clientes', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'VALORIZACIONES', render: renderizadores.VALORIZACIONES, label: 'Valorizaciones y Facturas', roles: ['GERENTE', 'RESIDENTE', 'CONTADOR'] },
    { id: 'PAGOS', render: renderizadores.PAGOS, label: 'Pasarela de Pagos', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'REPORTES', render: renderizadores.REPORTES, label: 'Reportes Gerenciales', roles: ['GERENTE', 'CONTADOR'] },
    { id: 'AUDITORIA', render: renderizadores.AUDITORIA, label: 'Bitácora de Auditoría', roles: ['GERENTE'] },
    { id: 'USUARIOS', render: renderizadores.USUARIOS, label: 'Usuarios y Roles', roles: ['ADMIN'] }
];


 if(new Set(modulos.map(m=>m.id)).size!==modulos.length)throw new Error('Identificador de modulo duplicado.');
 for(const m of modulos)if(typeof m.render!=='function')throw new Error(`Falta renderizador: ${m.id}`);
 return modulos;
}
