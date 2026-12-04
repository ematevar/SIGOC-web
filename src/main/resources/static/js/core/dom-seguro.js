import DOMPurify from './vendor/purify.es.mjs?v=fase3';

/** Único punto de montaje de plantillas: sanitiza antes de tocar el DOM vivo. */
export function montarHtmlSeguro(destino, contenido) {
    const contextos = {TABLE: ['<table>', '</table>', 'table'],
        TBODY: ['<table><tbody>', '</tbody></table>', 'tbody'],
        THEAD: ['<table><thead>', '</thead></table>', 'thead'],
        TR: ['<table><tbody><tr>', '</tr></tbody></table>', 'tr']};
    const contexto = contextos[destino.tagName];
    const texto = String(contenido ?? '');
    const fragmento = DOMPurify.sanitize(contexto ? contexto[0] + texto + contexto[1] : texto, {
        RETURN_DOM_FRAGMENT: true,
        USE_PROFILES: {html: true, svg: true},
        FORBID_TAGS: ['style', 'foreignObject', 'use', 'image'],
        FORBID_ATTR: ['srcdoc'],
        ALLOW_UNKNOWN_PROTOCOLS: false
    });
    if (contexto) {
        const tabla = fragmento.querySelector(contexto[2]);
        destino.replaceChildren(...(tabla ? Array.from(tabla.childNodes) : []));
    } else destino.replaceChildren(fragmento);
}
