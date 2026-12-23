package com.mycompany.myapp.repository;

/** Un nombre de titulaires sans carte, selon que leur dossier est verifie et qu'il porte une photo. */
public interface ComptePremieresCartes {
    boolean getValide();

    boolean getAvecPhoto();

    long getNombre();
}
