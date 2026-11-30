---
name: sigoc-ui-craft
description: Dirección de arte y sistema de diseño técnico para SIGOC Web (software de gestión de obras civiles). Úsalo siempre que se modifique CSS, HTML o vistas JS.
---

# Reglas de Diseño Visual (Anti-Genérico)
1. **Estética Industrial / Ingeniería Moderna (estilo Procore + Linear):**
   - Evita el estilo "plantilla genérica de IA" (sin sombras difusas grandes, sin bordes excesivamente redondeados, sin emojis en títulos).
   - Usa superficies limpias con bordes nítidos de 1px (#CBD5E1 / #E2E8F0), fondo base #F1F5F9 y tarjetas #FFFFFF con order-radius: 8px.
2. **Paleta Corporativa SIGOC:**
   - Sidebar y acentos primarios: Azul acero profundo #0B132B / #0F172A.
   - Acción primaria y foco: Azul cobalto técnico #1D4ED8 (hover #1E40AF).
   - Estados semánticos sobrios: Éxito #15803D sobre #DCFCE7, Alerta #B45309 sobre #FEF3C7, Error #B91C1C sobre #FEE2E2.
3. **Tipografía y Datos de Obra:**
   - Importa Plus Jakarta Sans (UI) y JetBrains Mono (códigos, montos S/, porcentajes, metrados) desde Google Fonts en index.html y login.html.
   - Alinea siempre columnas numéricas a la derecha con ont-variant-numeric: tabular-nums.
4. **Orden y Densidad:**
   - Agrupa el menú lateral por flujo operativo con micro-etiquetas en mayúsculas (11px, letter-spacing: 0.06em).
   - En formularios (orm-grid), alinea inputs, selects y botones a la misma altura (38px) con etiquetas claras arriba (12px, peso 600).
