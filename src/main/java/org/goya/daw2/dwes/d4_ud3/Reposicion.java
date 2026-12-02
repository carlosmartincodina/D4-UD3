package org.goya.daw2.dwes.d4_ud3;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class Reposicion {

	private Map<String, @NotNull(message = "Todas las cantidades deben ser un número.")
	                    @Min(value = 0, message = "El stock no puede ser negativo.")
				Integer> stock = new LinkedHashMap<>();

	public Map<String, Integer> getStock() {
		return stock;
	}

	public void setStock(Map<String, Integer> stock) {
		this.stock = stock;
	}
}
