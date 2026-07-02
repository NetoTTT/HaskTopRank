package com.hask.toprank.api;

import java.util.List;

/**
 * API pública do HaskTopRank.
 * Acesse via HaskTopRank.getAPI() após o plugin estar habilitado.
 */
public interface TopRankAPI {

    /**
     * Retorna o top N de um ranking registrado.
     * Inclui jogadores offline (se o cache tiver dados).
     */
    List<RankEntry> getTop(String rankingId, int n);

    /**
     * Força atualização imediata de um ranking específico.
     */
    void update(String rankingId);

    /**
     * Força atualização de todos os rankings.
     */
    void updateAll();

    /**
     * Verifica se um ranking com esse ID existe.
     */
    boolean exists(String rankingId);

    /**
     * Retorna os IDs de todos os rankings registrados.
     */
    java.util.Set<String> getRankingIds();
}
