/**
 * Validacion comun de formularios: filtra al escribir, muestra el error junto al campo
 * y evita envios duplicados. No reemplaza las reglas del servidor (ValidadorSigoc).
 * Nunca borra lo que la persona ya escribio.
 */

// Campos con formato peruano por id; un campo nuevo puede usar data-formato.
const FORMATO_POR_ID = {emDni: 'dni', prRuc: 'ruc', prTel: 'telefono', clTel: 'telefono'};
// Fin -> inicio: la fecha final no puede ser anterior a la inicial.
const PARES_FECHA = {obFin: 'obIni', valFin: 'valIni', clHasta: 'clDesde', ganttFin: 'ganttInicio', rpHasta: 'rpDesde'};

export const FORMATOS = {
    dni: {largo: 8, valido: v => /^\d{8}$/.test(v) && v !== '00000000',
        mensaje: 'El DNI debe tener exactamente 8 números.'},
    ruc: {largo: 11, valido: v => /^(10|15|17|20)\d{9}$/.test(v),
        mensaje: 'El RUC debe tener exactamente 11 números y empezar con 10, 15, 17 o 20.'},
    telefono: {largo: 9, valido: v => /^\d{7,9}$/.test(v),
        mensaje: 'El teléfono debe tener entre 7 y 9 números.'},
};

/** Formato aplicable a un campo, o null. El documento de clientes depende del tipo elegido. */
export function formatoDe(campo, documento) {
    if (campo.dataset?.formato) return campo.dataset.formato;
    if (campo.id === 'clDoc') return documento.getElementById?.('clTipo')?.value === 'DNI' ? 'dni' : 'ruc';
    return FORMATO_POR_ID[campo.id] || null;
}

/** Deja solo digitos hasta el largo del formato. */
export function soloDigitos(valor, largo) {
    return String(valor ?? '').replace(/\D/g, '').slice(0, largo);
}

/** Mensaje humano para un campo que el navegador marco invalido. */
export function mensajeNativo(campo) {
    const v = campo.validity || {};
    if (v.valueMissing) return campo.type === 'file' ? 'Elige un archivo.' : 'Este campo es obligatorio.';
    if (v.badInput) return 'Ingresa solo números.';
    if (v.typeMismatch) return campo.type === 'email' ? 'Ingresa un correo válido (ej. nombre@empresa.com).' : 'El formato no es válido.';
    if (v.rangeUnderflow) {
        const min = Number(campo.min);
        return min > 0 && min < 1 ? 'Ingresa un valor mayor que cero.' : `El valor mínimo es ${campo.min}.`;
    }
    if (v.rangeOverflow) return `El valor máximo es ${campo.max}.`;
    if (v.stepMismatch) return campo.step === '0.01' ? 'Usa como máximo 2 decimales.' : 'El valor no respeta el incremento permitido.';
    if (v.tooShort) return `Escribe al menos ${campo.minLength} caracteres.`;
    if (v.tooLong) return `Escribe como máximo ${campo.maxLength} caracteres.`;
    if (v.patternMismatch) return campo.title || 'El formato no es válido.';
    return campo.validationMessage || 'Revisa este campo.';
}

/** Reglas propias que el navegador no cubre. Devuelve el mensaje o null. */
export function errorPropio(campo, documento) {
    const valor = String(campo.value ?? '');
    const formato = formatoDe(campo, documento);
    if (formato && valor !== '' && FORMATOS[formato] && !FORMATOS[formato].valido(valor)) return FORMATOS[formato].mensaje;
    if (campo.type === 'number' && valor !== '') {
        const n = Number(valor);
        if (!Number.isFinite(n)) return 'Ingresa solo números.';
        if (n < 0 && campo.dataset?.permiteNegativo === undefined) return 'Ingresa un número positivo.';
    }
    const inicio = PARES_FECHA[campo.id] && documento.getElementById?.(PARES_FECHA[campo.id]);
    if (inicio?.value && valor && valor < inicio.value) return 'La fecha de fin no puede ser anterior a la fecha de inicio.';
    return null;
}

function contenedorDe(campo) {
    return campo.closest?.('.form-group') || campo.parentElement;
}

export function limpiarError(campo) {
    campo.removeAttribute?.('aria-invalid');
    contenedorDe(campo)?.querySelector?.(':scope > .field-error')?.remove();
}

export function mostrarError(campo, mensaje, documento) {
    limpiarError(campo);
    campo.setAttribute?.('aria-invalid', 'true');
    const aviso = documento.createElement('small');
    aviso.className = 'field-error';
    aviso.setAttribute?.('role', 'alert');
    aviso.textContent = mensaje;
    contenedorDe(campo)?.appendChild(aviso);
}

const esTexto = c => (c.tagName === 'TEXTAREA' || (c.tagName === 'INPUT' && ['text', 'search', 'email', 'tel', ''].includes(c.type)))
    && !c.readOnly && !c.disabled && c.type !== 'password';

/** Revisa un formulario ya aprobado por el navegador. Devuelve el primer campo con error. */
export function revisarFormulario(form, documento) {
    let primero = null;
    for (const campo of form.querySelectorAll('input, textarea, select')) {
        if (esTexto(campo) && campo.value !== campo.value.trim()) campo.value = campo.value.trim();
        let mensaje = null;
        if (campo.required && !campo.disabled && campo.type !== 'file' && String(campo.value).trim() === '') mensaje = 'Este campo es obligatorio.';
        else mensaje = errorPropio(campo, documento);
        if (mensaje) {
            mostrarError(campo, mensaje, documento);
            primero ??= campo;
        } else if (campo.getAttribute?.('aria-invalid')) limpiarError(campo);
    }
    return primero;
}

const botonesEnvio = form => [...form.querySelectorAll('button[type="submit"], button:not([type]), input[type="submit"]')];

/**
 * Instala la validacion en el documento y devuelve un envoltorio para la API:
 * el boton de envio queda deshabilitado hasta que terminan las solicitudes que provoco.
 */
export function instalarValidacion(documento, {espera = 200} = {}) {
    if (typeof documento?.addEventListener !== 'function') return api => api;
    let enCurso = 0;
    const bloqueados = new Set();
    const liberar = () => {
        if (enCurso > 0) return;
        for (const form of bloqueados) {
            form.removeAttribute('aria-busy');
            for (const b of botonesEnvio(form)) {
                if (b.dataset.sigocBloqueado) { b.disabled = false; b.classList.remove('is-loading'); delete b.dataset.sigocBloqueado; }
            }
        }
        bloqueados.clear();
    };

    documento.addEventListener('input', e => {
        const campo = e.target;
        if (!campo?.matches?.('input, textarea, select')) return;
        const formato = formatoDe(campo, documento);
        if (formato && FORMATOS[formato]) {
            const limpio = soloDigitos(campo.value, FORMATOS[formato].largo);
            if (limpio !== campo.value) campo.value = limpio;
        }
        if (campo.getAttribute('aria-invalid')) limpiarError(campo);
    }, true);
    documento.addEventListener('change', e => {
        if (e.target?.id === 'clTipo') {
            const doc = documento.getElementById('clDoc');
            if (doc?.getAttribute('aria-invalid')) limpiarError(doc);
        }
        if (e.target?.getAttribute?.('aria-invalid')) limpiarError(e.target);
    }, true);
    // En campos numericos no tienen sentido la notacion cientifica ni los signos.
    documento.addEventListener('keydown', e => {
        const campo = e.target;
        if (campo?.type === 'number' && ['e', 'E', '+'].includes(e.key)) e.preventDefault();
        if (campo?.type === 'number' && e.key === '-' && campo.dataset.permiteNegativo === undefined) e.preventDefault();
    }, true);
    documento.addEventListener('invalid', e => {
        e.preventDefault();
        const campo = e.target;
        // Si el campo tiene formato peruano, su mensaje explica mejor que el generico del navegador.
        const formato = formatoDe(campo, documento);
        const propio = campo.value && formato && FORMATOS[formato] && !FORMATOS[formato].valido(campo.value) ? FORMATOS[formato].mensaje : null;
        mostrarError(campo, propio || mensajeNativo(campo), documento);
        const form = campo.form;
        if (form && form.querySelector('[aria-invalid="true"]') === campo) campo.focus();
    }, true);
    documento.addEventListener('submit', e => {
        const form = e.target;
        if (form?.tagName !== 'FORM' || form.hasAttribute('data-sin-validacion')) return;
        const primero = revisarFormulario(form, documento);
        if (primero) {
            e.preventDefault();
            e.stopImmediatePropagation();
            primero.focus();
            return;
        }
        if (bloqueados.has(form)) {
            e.preventDefault();
            e.stopImmediatePropagation();
            return;
        }
        bloqueados.add(form);
        form.setAttribute('aria-busy', 'true');
        for (const b of botonesEnvio(form)) {
            if (!b.disabled) { b.disabled = true; b.classList.add('is-loading'); b.dataset.sigocBloqueado = '1'; }
        }
        setTimeout(liberar, espera);
    }, true);

    return api => async (...args) => {
        enCurso++;
        try {
            return await api(...args);
        } finally {
            enCurso--;
            setTimeout(liberar, 0);
        }
    };
}
