package tn.kine.rendezvous.service;

/**
 * Ce que le port {@link ControleAccord} renvoie après avoir verrouillé la PEC : accord en attente (alors tout est « sans accord », jamais hors
 * accord) et nombre de séances qui comptent encore normalement ({@code max(0, autorisées - faites)}, zéro si REFUSEE).
 */
public record PlacesPec(boolean accordEnAttente, int placesNormales) {}
