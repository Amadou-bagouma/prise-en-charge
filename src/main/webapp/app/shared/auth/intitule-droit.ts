/**
 * Le nom d'un droit, en clair et en court : `ROLE_AGENT_CONSULTER` devient « Agent consulter ».
 *
 * La description complète dit ce que le droit autorise, en une phrase : trois phrases sur une
 * ligne de tableau la rendent illisible. L'écran porte donc l'intitulé court, et le nom exact ou
 * la phrase restent en infobulle.
 */
export function intituleDroit(droit: string): string {
  const mots = droit
    .replace(/^ROLE_/, '')
    .toLowerCase()
    .replaceAll('_', ' ');
  return mots.charAt(0).toUpperCase() + mots.slice(1);
}
