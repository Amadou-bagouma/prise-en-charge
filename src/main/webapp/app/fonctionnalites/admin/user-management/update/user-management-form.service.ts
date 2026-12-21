import { Service } from '@angular/core';
import { FormControl, FormGroup, Validators } from '@angular/forms';

import dayjs from 'dayjs/esm';

import { DATE_TIME_FORMAT } from 'app/config';
import { IUserManagement, NewUserManagement } from '../user-management.model';

/**
 * A partial Type with required key is used as form input.
 */
type PartialWithRequiredKeyOf<T extends { login: unknown }> = Partial<Omit<T, 'login'>> & { login: T['login'] };

/**
 * Type for createFormGroup and resetForm argument.
 * It accepts IUserManagement for edit and NewUserManagementFormGroupInput for create.
 */
type UserManagementFormGroupInput = IUserManagement | PartialWithRequiredKeyOf<NewUserManagement>;

/**
 * Type that converts some properties for forms.
 */
type FormValueOf<T extends IUserManagement | NewUserManagement> = Omit<T, 'createdDate' | 'lastModifiedDate'> & {
  createdDate?: string | null;
  lastModifiedDate?: string | null;
};

type UserManagementFormRawValue = FormValueOf<IUserManagement>;

type NewUserManagementFormRawValue = FormValueOf<NewUserManagement>;

type UserManagementFormDefaults = Pick<
  NewUserManagement,
  'login' | 'activated' | 'langKey' | 'createdDate' | 'lastModifiedDate' | 'profil' | 'agent' | 'region'
>;

type UserManagementFormGroupContent = {
  id: FormControl<UserManagementFormRawValue['id']>;
  login: FormControl<UserManagementFormRawValue['login'] | NewUserManagement['login']>;
  firstName: FormControl<UserManagementFormRawValue['firstName']>;
  lastName: FormControl<UserManagementFormRawValue['lastName']>;
  activated: FormControl<UserManagementFormRawValue['activated']>;
  password: FormControl<UserManagementFormRawValue['password']>;
  langKey: FormControl<UserManagementFormRawValue['langKey']>;
  imageUrl: FormControl<UserManagementFormRawValue['imageUrl']>;
  signature: FormControl<UserManagementFormRawValue['signature']>;
  signatureContentType: FormControl<UserManagementFormRawValue['signatureContentType']>;
  createdBy: FormControl<UserManagementFormRawValue['createdBy']>;
  createdDate: FormControl<UserManagementFormRawValue['createdDate']>;
  lastModifiedBy: FormControl<UserManagementFormRawValue['lastModifiedBy']>;
  lastModifiedDate: FormControl<UserManagementFormRawValue['lastModifiedDate']>;
  profil: FormControl<UserManagementFormRawValue['profil']>;
  agent: FormControl<UserManagementFormRawValue['agent']>;
  region: FormControl<UserManagementFormRawValue['region']>;
};

export type UserManagementFormGroup = FormGroup<UserManagementFormGroupContent>;

@Service()
export class UserManagementFormService {
  createUserManagementFormGroup(userManagement?: UserManagementFormGroupInput): UserManagementFormGroup {
    const userManagementRawValue = this.convertUserManagementToUserManagementRawValue({
      ...this.getFormDefaults(),
      ...(userManagement ?? { login: null }),
    });

    return new FormGroup<UserManagementFormGroupContent>({
      id: new FormControl(userManagementRawValue.id),
      login: new FormControl(userManagementRawValue.login, {
        nonNullable: true,
        validators: [
          Validators.required,
          Validators.maxLength(50),
          Validators.pattern('^[a-zA-Z0-9!$&*+=?^_`{|}~.-]+@[a-zA-Z0-9-]+(?:\\.[a-zA-Z0-9-]+)*$|^[_.@A-Za-z0-9-]+$'), // NOSONAR
        ],
      }),
      firstName: new FormControl(userManagementRawValue.firstName, {
        validators: [Validators.maxLength(50)],
      }),
      lastName: new FormControl(userManagementRawValue.lastName, {
        validators: [Validators.maxLength(50)],
      }),
      activated: new FormControl(userManagementRawValue.activated),
      password: new FormControl(userManagementRawValue.password, {
        validators: [Validators.minLength(8), Validators.maxLength(100)],
      }),
      langKey: new FormControl(userManagementRawValue.langKey, {
        validators: [Validators.maxLength(10)],
      }),
      imageUrl: new FormControl(userManagementRawValue.imageUrl, {
        validators: [Validators.maxLength(256)],
      }),
      signature: new FormControl(userManagementRawValue.signature),
      signatureContentType: new FormControl(userManagementRawValue.signatureContentType),
      createdBy: new FormControl(userManagementRawValue.createdBy),
      createdDate: new FormControl(userManagementRawValue.createdDate),
      lastModifiedBy: new FormControl(userManagementRawValue.lastModifiedBy),
      lastModifiedDate: new FormControl(userManagementRawValue.lastModifiedDate),
      profil: new FormControl(userManagementRawValue.profil, {
        validators: [Validators.required],
      }),
      // Facultatif : la plupart des comptes sont ceux du personnel administratif, qui instruit
      // les dossiers des autres sans etre lui-meme beneficiaire.
      agent: new FormControl(userManagementRawValue.agent ?? null),
      // Obligatoire sauf pour un administrateur, et reprise de l'agent quand il y en a un : la
      // règle dépend de deux autres champs, c'est l'écran qui la porte (voir UserManagementUpdate).
      region: new FormControl(userManagementRawValue.region ?? null),
    });
  }

  getUserManagement(form: UserManagementFormGroup): IUserManagement | NewUserManagement {
    return this.convertUserManagementRawValueToUserManagement(form.getRawValue());
  }

  resetForm(form: UserManagementFormGroup, userManagement: UserManagementFormGroupInput): void {
    const userManagementRawValue = this.convertUserManagementToUserManagementRawValue({ ...this.getFormDefaults(), ...userManagement });
    form.reset({
      ...userManagementRawValue,
    });
  }

  private getFormDefaults(): UserManagementFormDefaults {
    const currentTime = dayjs();

    return {
      login: null,
      activated: true,
      langKey: 'fr',
      createdDate: currentTime,
      lastModifiedDate: currentTime,
      profil: null,
      agent: null,
      region: null,
    };
  }

  private convertUserManagementRawValueToUserManagement(
    rawUserManagement: UserManagementFormRawValue | NewUserManagementFormRawValue,
  ): IUserManagement | NewUserManagement {
    return {
      ...rawUserManagement,
      createdDate: dayjs(rawUserManagement.createdDate, DATE_TIME_FORMAT),
      lastModifiedDate: dayjs(rawUserManagement.lastModifiedDate, DATE_TIME_FORMAT),
    };
  }

  private convertUserManagementToUserManagementRawValue(
    userManagement: IUserManagement | (Partial<NewUserManagement> & UserManagementFormDefaults),
  ): UserManagementFormRawValue | PartialWithRequiredKeyOf<NewUserManagementFormRawValue> {
    return {
      ...userManagement,
      createdDate: userManagement.createdDate ? userManagement.createdDate.format(DATE_TIME_FORMAT) : undefined,
      lastModifiedDate: userManagement.lastModifiedDate ? userManagement.lastModifiedDate.format(DATE_TIME_FORMAT) : undefined,
      profil: userManagement.profil ?? null,
      agent: userManagement.agent ?? null,
      region: userManagement.region ?? null,
    };
  }
}
