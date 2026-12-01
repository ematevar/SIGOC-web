export function leerSesion(dataset){
return {
    username: dataset.username || '',
    nombre: dataset.nombre || '',
    rol: dataset.rol || '',
    rolEtiqueta: dataset.rolEtiqueta || '',
    requiereCambioClave: dataset.cambioClave === 'true',
    csrfToken: dataset.csrf || ''
};

}
