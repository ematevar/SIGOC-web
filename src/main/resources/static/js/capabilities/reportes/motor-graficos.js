import '../../../vendor/echarts.min.js?v=fase3';

/** Un gráfico, un observer y una limpieza explícita al salir de su vista. */
export function montarGrafico(destino, opciones, alSalir = () => {}) {
    const motor = globalThis.echarts;
    motor.getInstanceByDom(destino)?.dispose();
    const grafico = motor.init(destino, null, {renderer: 'canvas'});
    try {
        grafico.setOption({animation: false, aria: {enabled: true}, ...opciones,
            tooltip: {...opciones.tooltip, confine: true, renderMode: 'richText'}});
    } catch(error) {grafico.dispose();throw error;}
    const observer = new ResizeObserver(() => {if (!grafico.isDisposed()) grafico.resize();});
    observer.observe(destino);
    const limpiar = () => {observer.disconnect(); if (!grafico.isDisposed()) grafico.dispose();};
    alSalir(limpiar);
    return {grafico, limpiar};
}
