/** Les formats qu'un guichet reçoit réellement : photo d'ordonnance, PDF scanné, document Word. */
export const TYPES_ACCEPTES = [
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/heic',
  'application/pdf',
  'application/msword',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
];

/** Au-delà, c'est un scan à reprendre, pas une pièce à joindre. Même limite qu'au serveur. */
export const TAILLE_MAX_OCTETS = 10 * 1024 * 1024;

/** Un fichier lu et encodé, prêt à partir avec la pièce. */
export interface FichierLu {
  nom: string;
  contenu: string;
  contenuContentType: string;
  tailleFichier: number;
}

/** Ce qui empêche de joindre un fichier ; sert aussi de clé de traduction. */
export type RefusFichier = 'refusType' | 'refusTaille' | 'refusLecture';

export function refusDuFichier(fichier: File): RefusFichier | null {
  if (!TYPES_ACCEPTES.includes(fichier.type)) {
    return 'refusType';
  }
  if (fichier.size > TAILLE_MAX_OCTETS) {
    return 'refusTaille';
  }
  // Un fichier vide serait enregistré comme une pièce sans document.
  return fichier.size === 0 ? 'refusLecture' : null;
}

export async function lireFichier(fichier: File): Promise<FichierLu> {
  const url = await new Promise<string>((resolve, reject) => {
    const lecteur = new FileReader();
    lecteur.onload = () => resolve(lecteur.result as string);
    lecteur.onerror = () => reject(new Error('Lecture du fichier impossible'));
    lecteur.readAsDataURL(fichier);
  });
  return {
    nom: fichier.name,
    // `readAsDataURL` rend « data:<type>;base64,<contenu> » : seule la part encodée est envoyée.
    contenu: url.slice(url.indexOf(',') + 1),
    contenuContentType: fichier.type,
    tailleFichier: fichier.size,
  };
}

/** La taille en clair : « 2.4 Mo » se lit, « 2517294 » non. */
export function tailleLisible(octets?: number | null): string {
  if (octets === null || octets === undefined) {
    return '';
  }
  if (octets < 1024) {
    return `${octets} o`;
  }
  return octets < 1024 * 1024 ? `${(octets / 1024).toFixed(0)} Ko` : `${(octets / (1024 * 1024)).toFixed(1)} Mo`;
}
