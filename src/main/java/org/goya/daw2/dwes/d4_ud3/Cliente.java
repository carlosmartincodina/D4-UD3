package org.goya.daw2.dwes.d4_ud3;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class Cliente {

	@NotBlank(message = "Debes escribir tu nombre.")
	private String nombre;

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}
}
