const READY = 'data-search-ready';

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
    input.className = 'form-control pec-select-recherche__champ';
    input.autocomplete = 'off';
    input.setAttribute('role', 'combobox');
    input.setAttribute('aria-autocomplete', 'list');
    input.setAttribute('aria-haspopup', 'listbox');
    input.setAttribute('aria-expanded', 'false');
    input.setAttribute('aria-label', select.getAttribute('aria-label') ?? 'Rechercher une option');
    input.id = select.id ? `${select.id}-recherche` : `select-recherche-${Math.random().toString(36).slice(2)}`;

    const liste = document.createElement('div');
    liste.className = 'pec-select-recherche__liste';
    liste.setAttribute('role', 'listbox');
    liste.hidden = true;
    wrapper.append(input, liste);
    select.before(wrapper);

    document
      .querySelectorAll<HTMLLabelElement>(`label[for="${CSS.escape(select.id)}"]`)
      .forEach(label => label.setAttribute('for', input.id));
    select.classList.add('pec-select-recherche__natif');
    select.tabIndex = -1;
    select.setAttribute('aria-hidden', 'true');

    const options = (): HTMLOptionElement[] => Array.from(select.options).filter(option => !option.disabled);
    const synchroniser = (): void => {
      const selection = select.selectedOptions.item(0);
      input.value = selection?.textContent?.trim() ?? '';
      input.disabled = select.disabled;
      input.classList.toggle('is-invalid', select.classList.contains('is-invalid'));
      input.classList.toggle('ng-invalid', select.classList.contains('ng-invalid'));
    };
    const fermer = (): void => {
      liste.hidden = true;
      input.setAttribute('aria-expanded', 'false');
      input.removeAttribute('aria-activedescendant');
    };
    const afficher = (): void => {
      const recherche = normaliser(input.value);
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

    input.addEventListener('focus', () => {
      synchroniser();
      input.select();
      afficher();
    });
    input.addEventListener('input', afficher);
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
        fermer();
        synchroniser();
      }
    });
    input.addEventListener('blur', () => window.setTimeout(fermer, 120));
    select.addEventListener('change', synchroniser);
    new MutationObserver(synchroniser).observe(select, { attributes: true, attributeFilter: ['class', 'disabled'] });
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
