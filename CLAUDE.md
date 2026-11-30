# SIGOC Web - Contexto del Proyecto
- Stack: Spring Boot + Thymeleaf + Vanilla JS + CSS nativo (src/main/resources/static/css/sigoc.css).
- Regla crítica: NUNCA modificar IDs del DOM (sidebarNav, iewTitle, moduleContainer, globalAlert, stockAlertBanner, modalClave, tnLogout, tnAbrirClave, formularios y tablas) ni atributos 	h:*.
- Al editar UI/UX, leer únicamente 	emplates/*.html, static/css/sigoc.css y static/js/*.js. No leer carpetas Java a menos que se pida explícitamente.
