package org.goya.daw2.dwes.d4_ud3;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class Carrito {

	private Map<String, @NotNull(message = "Todas las cantidades deben ser un número.")
	                    @Min(value = 0, message = "Las cantidades no pueden ser negativas.")
				Integer> cantidades = new LinkedHashMap<>();

	public Map<String, Integer> getCantidades() {
		return cantidades;
	}

	public void setCantidades(Map<String, Integer> cantidades) {
		this.cantidades = cantidades;
	}
}
