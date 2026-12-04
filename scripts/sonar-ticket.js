/** Un marcador escrito por un tercero no acredita un ticket de la sincronización. */
export function claveDeTicketConfiable(ticket, esMantenedor = false) {
    const bot = ticket.user?.login === 'github-actions[bot]' && ticket.user?.type === 'Bot';
    if (!bot && !esMantenedor) return null;
    const marcas = [...(ticket.body ?? '').matchAll(/^<!-- sonarcloud-issue-key: ([A-Za-z0-9_:-]{1,100}) -->$/gm)];
    return marcas.length === 1 ? marcas[0][1] : null;
}
