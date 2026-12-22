const READY = 'data-search-ready';

/** Ce qui décrit l'état du sélecteur aux lecteurs d'écran doit suivre sur le champ réellement affiché. */
const ATTRIBUTS_ARIA = ['aria-invalid', 'aria-describedby', 'aria-required'];

/** Ajoute un champ de filtrage aux sélecteurs natifs, sans remplacer leur liaison Angular. */
export function activerRechercheDansLesSelecteurs(): void {
  if (typeof document === 'undefined') {
    return;
  }

  const installer = (select: HTMLSelectElement): void => {
    if (select.hasAttribute(READY) || select.multiple) {
      return;
    }
    select.setAttribute(READY, '');

    const wrapper = document.createElement('div');
    wrapper.className = 'pec-select-recherche';
    const input = document.createElement('input');
    input.type = 'text';
    // Le champ affiché garde l'habillage du sélecteur qu'il remplace.
    const habillage = select.classList.contains('pec-champ__ctrl') ? 'pec-champ__ctrl' : 'form-control';
    input.className = `${habillage} pec-select-recherche__champ`;
    input.autocomplete = 'off';
    input.setAttribute('role', 'combobox');
    input.setAttribute('aria-autocomplete', 'list');
    input.setAttribute('aria-haspopup', 'listbox');
    input.setAttribute('aria-expanded', 'false');
    input.id = select.id ? `${select.id}-recherche` : `select-recherche-${Math.random().toString(36).slice(2)}`;

    const liste = document.createElement('div');
    liste.className = 'pec-select-recherche__liste';
    liste.setAttribute('role', 'listbox');
    liste.hidden = true;
    wrapper.append(input, liste);
    select.before(wrapper);

    const libelles = select.id ? document.querySelectorAll<HTMLLabelElement>(`label[for="${CSS.escape(select.id)}"]`) : [];
    libelles.forEach(label => label.setAttribute('for', input.id));
    // Un aria-label masquerait le libellé visible : il ne sert qu'aux sélecteurs qui n'en ont pas.
    const ariaLabel = select.getAttribute('aria-label') ?? (libelles.length ? null : 'Rechercher une option');
    if (ariaLabel) {
      input.setAttribute('aria-label', ariaLabel);
    }
    select.classList.add('pec-select-recherche__natif');
    select.tabIndex = -1;
    select.setAttribute('aria-hidden', 'true');

    const options = (): HTMLOptionElement[] => Array.from(select.options).filter(option => !option.disabled);
    const synchroniserValeur = (): void => {
      const selection = select.selectedOptions.item(0);
      input.value = selection?.textContent?.trim() ?? '';
    };
    const synchroniserEtat = (): void => {
      input.disabled = select.disabled;
      input.classList.toggle('is-invalid', select.classList.contains('is-invalid'));
      input.classList.toggle('ng-invalid', select.classList.contains('ng-invalid'));
      ATTRIBUTS_ARIA.forEach(attribut => {
        const valeur = select.getAttribute(attribut);
        if (valeur === null) {
          input.removeAttribute(attribut);
        } else {
          input.setAttribute(attribut, valeur);
        }
      });
    };
    const synchroniser = (): void => {
      synchroniserValeur();
      synchroniserEtat();
    };
    const fermer = (): void => {
      liste.hidden = true;
      input.setAttribute('aria-expanded', 'false');
      input.removeAttribute('aria-activedescendant');
    };
    // À l'ouverture, le champ contient la valeur choisie et non une recherche : filtrer dessus ne
    // laisserait qu'elle, et obligerait à l'effacer pour voir les autres choix.
    const afficher = (toutes = false): void => {
      const recherche = toutes ? '' : normaliser(input.value);
      liste.replaceChildren();
      options()
        .filter(option => !recherche || normaliser(option.textContent ?? '').includes(recherche))
        .forEach((option, index) => {
          const bouton = document.createElement('button');
          bouton.type = 'button';
          bouton.className = 'pec-select-recherche__option';
          bouton.setAttribute('role', 'option');
          bouton.id = `${input.id}-option-${index}`;
          bouton.setAttribute('aria-selected', String(option.selected));
          bouton.textContent = option.textContent?.trim() || '—';
          bouton.addEventListener('mousedown', event => event.preventDefault());
          bouton.addEventListener('click', () => {
            select.value = option.value;
            select.dispatchEvent(new Event('change', { bubbles: true }));
            synchroniser();
            fermer();
          });
          liste.append(bouton);
        });
      liste.hidden = false;
      input.setAttribute('aria-expanded', 'true');
    };

    const ouvrir = (): void => {
      afficher(true);
      liste.querySelector<HTMLElement>('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest' });
    };

    input.addEventListener('focus', () => {
      synchroniser();
      input.select();
      ouvrir();
    });
    // Après un choix, le champ garde le focus : un nouveau clic doit rouvrir la liste.
    input.addEventListener('click', () => {
      if (liste.hidden) {
        ouvrir();
      }
    });
    input.addEventListener('input', () => afficher());
    input.addEventListener('keydown', event => {
      const items = Array.from(liste.querySelectorAll<HTMLButtonElement>('[role="option"]'));
      const active = liste.querySelector<HTMLButtonElement>('[aria-current="true"]');
      let index = active ? items.indexOf(active) : -1;
      if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        event.preventDefault();
        if (!items.length) return;
        index = (index + (event.key === 'ArrowDown' ? 1 : items.length - 1)) % items.length;
        items.forEach(item => item.removeAttribute('aria-current'));
        items[index].setAttribute('aria-current', 'true');
        input.setAttribute('aria-activedescendant', items[index].id);
        items[index].scrollIntoView({ block: 'nearest' });
      } else if (event.key === 'Enter' && index >= 0) {
        event.preventDefault();
        items[index].click();
      } else if (event.key === 'Escape') {
        if (!liste.hidden) {
          // Échap referme la liste, pas la fenêtre qui la contient : la saisie serait perdue.
          event.stopPropagation();
        }
        fermer();
        synchroniser();
      }
    });
    input.addEventListener('blur', () => window.setTimeout(fermer, 120));
    select.addEventListener('change', synchroniser);
    new MutationObserver(() => {
      synchroniserEtat();
      // Les options et leurs traductions peuvent arriver après coup : le texte affiché suit,
      // sauf pendant une recherche, qu'il effacerait.
      if (document.activeElement !== input) {
        synchroniserValeur();
      }
    }).observe(select, {
      attributes: true,
      attributeFilter: ['class', 'disabled', ...ATTRIBUTS_ARIA],
      childList: true,
      characterData: true,
      subtree: true,
    });
    synchroniser();
  };

  const parcourir = (racine: ParentNode): void => racine.querySelectorAll<HTMLSelectElement>('select').forEach(installer);
  parcourir(document);
  new MutationObserver(changements =>
    changements.forEach(changement =>
      changement.addedNodes.forEach(node => {
        if (node instanceof Element) {
          if (node.matches('select')) installer(node as HTMLSelectElement);
          parcourir(node);
        }
      }),
    ),
  ).observe(document.body, { childList: true, subtree: true });
}

function normaliser(valeur: string): string {
  return valeur
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase();
}
