import { Service } from '@angular/core';
import { FormControl, FormGroup, Validators } from '@angular/forms';

import { IAgent, NewAgent } from '../agent.model';

/**
 * A partial Type with required key is used as form input.
 */
type PartialWithRequiredKeyOf<T extends { id: unknown }> = Partial<Omit<T, 'id'>> & { id: T['id'] };

/**
 * Type for createFormGroup and resetForm argument.
 * It accepts IAgent for edit and NewAgentFormGroupInput for create.
 */
type AgentFormGroupInput = IAgent | PartialWithRequiredKeyOf<NewAgent>;

type AgentFormDefaults = Pick<NewAgent, 'id' | 'detache'>;

type AgentFormGroupContent = {
  id: FormControl<IAgent['id'] | NewAgent['id']>;
  matricule: FormControl<IAgent['matricule']>;
  nom: FormControl<IAgent['nom']>;
  prenom: FormControl<IAgent['prenom']>;
  dateNaissance: FormControl<IAgent['dateNaissance']>;
  lieuNaissance: FormControl<IAgent['lieuNaissance']>;
  sexe: FormControl<IAgent['sexe']>;
  groupe: FormControl<IAgent['groupe']>;
  dateEmbauche: FormControl<IAgent['dateEmbauche']>;
  telephone: FormControl<IAgent['telephone']>;
  personneAContacter: FormControl<IAgent['personneAContacter']>;
  groupeSanguin: FormControl<IAgent['groupeSanguin']>;
  fonction: FormControl<IAgent['fonction']>;
  photo: FormControl<IAgent['photo']>;
  photoContentType: FormControl<IAgent['photoContentType']>;
  direction: FormControl<IAgent['direction']>;
  gestion: FormControl<IAgent['gestion']>;
  neVers: FormControl<IAgent['neVers']>;
  detache: FormControl<IAgent['detache']>;
  organismeOrigine: FormControl<IAgent['organismeOrigine']>;
};

export type AgentFormGroup = FormGroup<AgentFormGroupContent>;

@Service()
export class AgentFormService {
  createAgentFormGroup(agent?: AgentFormGroupInput): AgentFormGroup {
    const agentRawValue = {
      ...this.getFormDefaults(),
      ...(agent ?? { id: null }),
    };

    return new FormGroup<AgentFormGroupContent>({
      id: new FormControl(
        { value: agentRawValue.id, disabled: true },
        {
          nonNullable: true,
          validators: [Validators.required],
        },
      ),
      matricule: new FormControl(agentRawValue.matricule, {
        validators: [Validators.required],
      }),
      nom: new FormControl(agentRawValue.nom, {
        validators: [Validators.required],
      }),
      prenom: new FormControl(agentRawValue.prenom, {
        validators: [Validators.required],
      }),
      dateNaissance: new FormControl(agentRawValue.dateNaissance),
      lieuNaissance: new FormControl(agentRawValue.lieuNaissance, {
        validators: [Validators.maxLength(255)],
      }),
      sexe: new FormControl(agentRawValue.sexe),
      groupe: new FormControl(agentRawValue.groupe),
      dateEmbauche: new FormControl(agentRawValue.dateEmbauche),
      telephone: new FormControl(agentRawValue.telephone),
      personneAContacter: new FormControl(agentRawValue.personneAContacter, { validators: [Validators.maxLength(255)] }),
      groupeSanguin: new FormControl(agentRawValue.groupeSanguin ?? null),
      fonction: new FormControl(agentRawValue.fonction),
      photo: new FormControl(agentRawValue.photo),
      photoContentType: new FormControl(agentRawValue.photoContentType),
      direction: new FormControl(agentRawValue.direction),
      gestion: new FormControl(agentRawValue.gestion),
      neVers: new FormControl(agentRawValue.neVers ?? null),
      detache: new FormControl(agentRawValue.detache ?? false),
      organismeOrigine: new FormControl(agentRawValue.organismeOrigine, { validators: [Validators.maxLength(255)] }),
    });
  }

  getAgent(form: AgentFormGroup): IAgent | NewAgent {
    return form.getRawValue();
  }

  resetForm(form: AgentFormGroup, agent: AgentFormGroupInput): void {
    const agentRawValue = { ...this.getFormDefaults(), ...agent };
    form.reset({
      ...agentRawValue,
      id: { value: agentRawValue.id, disabled: true },
    });
  }

  private getFormDefaults(): AgentFormDefaults {
    return {
      id: null,
      detache: false,
    };
  }
}
