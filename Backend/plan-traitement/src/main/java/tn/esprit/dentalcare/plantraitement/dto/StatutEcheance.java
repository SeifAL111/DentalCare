package tn.esprit.dentalcare.plantraitement.dto;

/** Déduit de l'échéance et du plan : rien de plus n'est stocké en base. */
public enum StatutEcheance {
    A_REGLER,
    REGLEE,
    /** Le plan est abandonné et l'échéance n'était pas réglée. */
    ANNULEE
}
