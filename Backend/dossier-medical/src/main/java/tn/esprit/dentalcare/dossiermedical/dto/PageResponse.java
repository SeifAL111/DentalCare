package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Page de résultats au format stable, plutôt que de sérialiser directement l'objet Page de Spring Data.
 */
public record PageResponse<T>(
        List<T> contenu,
        @Schema(example = "0") int page,
        @Schema(example = "20") int taille,
        @Schema(example = "5") long totalElements,
        @Schema(example = "1") int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
