package com.upbunify.dto;

import java.util.List;

/** O pagina dintr-o lista; {@code nextCursor} e null pe ultima pagina. */
public record PageResponse<T>(List<T> items, String nextCursor) {
}
