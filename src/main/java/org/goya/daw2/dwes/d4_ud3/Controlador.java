package org.goya.daw2.dwes.d4_ud3;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.SessionAttributes;

@SpringBootApplication
@Controller
@SessionAttributes({"cliente", "carrito"})
public class Controlador {

	public static void main(String[] args) {
		SpringApplication.run(Controlador.class, args);
	}

	// Fichero donde se anota cada compra realizada
	private static final String FICHERO_LOG = "compras.log";

	// Precio de cada producto. LinkedHashMap mantiene el orden en que se añaden.
	// Sus claves son la lista de productos de la tienda.
	private static final Map<String, Double> PRECIOS = new LinkedHashMap<>();
	static {
		PRECIOS.put("Rioja", 8.50);
		PRECIOS.put("Estrella", 1.20);
		PRECIOS.put("Sidra", 3.00);
		PRECIOS.put("Horchata", 2.50);
		PRECIOS.put("Vermut", 9.00);
		PRECIOS.put("Cava", 6.50);
	}

	// Una sola instancia del repositorio: carga stock.data al arrancar y lo guarda tras cada cambio
	private RepositorioStock repositorio = new RepositorioStock();

	// ---------------------------------------------------------------
	// Métodos auxiliares
	// ---------------------------------------------------------------

	// Devuelve el stock actual de cada producto, en el orden de la tienda.
	// Si un producto no está en el fichero (todavía no se ha inicializado) se considera stock 0.
	private Map<String, Integer> stockActual() {
		Map<String, Integer> stock = new LinkedHashMap<>();
		for (String producto : PRECIOS.keySet()) {
			Integer cantidad = repositorio.getOne(producto);
			stock.put(producto, cantidad == null ? 0 : cantidad);
		}
		return stock;
	}

	// Prepara el modelo de la página del carrito y devuelve la plantilla.
	// Si "ajustar" es true, las cantidades que superan el stock se bajan al máximo disponible.
	// "avisos" son los mensajes que se mostrarán al usuario.
	private String mostrarCarrito(Model model, Carrito carrito, List<String> avisos, boolean ajustar) {
		Map<String, Integer> stock = stockActual();
		double total = 0;

		for (Map.Entry<String, Double> producto : PRECIOS.entrySet()) {
			String nombre = producto.getKey();
			Integer pedido = carrito.getCantidades().get(nombre);

			if (pedido == null || pedido < 0) {
				pedido = 0;
			}
			if (ajustar && pedido > stock.get(nombre)) {
				avisos.add("De " + nombre + " solo quedan " + stock.get(nombre)
						+" unidades. La cantidad se ha ajustado al máximo disponible.");
				pedido = stock.get(nombre);
			}
			carrito.getCantidades().put(nombre, pedido);
			total += pedido * producto.getValue();
		}

		model.addAttribute("precios", PRECIOS);
		model.addAttribute("stock", stock);
		model.addAttribute("total", total);
		model.addAttribute("avisos", avisos);
		return "carrito";
	}

	private void registrarCompra(String usuario, Map<String, Integer> comprados) {
		// El segundo parámetro "true" hace que se añada al final sin borrar lo anterior
		try (PrintWriter salida = new PrintWriter(new FileWriter(FICHERO_LOG, true))) {
			StringBuilder linea = new StringBuilder("Usuario: " + usuario);
			for (Map.Entry<String, Integer> producto : comprados.entrySet()) {
				linea.append(" | ").append(producto.getKey()).append(": ").append(producto.getValue());
			}
			salida.println(linea);
		} catch (IOException e) {
			System.err.println("ERROR ESCRIBIENDO EL LOG DE COMPRAS");
		}
	}

	// ---------------------------------------------------------------
	// Inicialización del stock (se llama una sola vez desde el navegador)
	// ---------------------------------------------------------------

	@GetMapping("/inicializar")
	@ResponseBody
	public String inicializar() {
		// Mapa con el stock inicial de cada producto
		Map<String, Integer> inicial = new HashMap<>();
		inicial.put("Rioja", 20);
		inicial.put("Estrella", 50);
		inicial.put("Sidra", 30);
		inicial.put("Horchata", 25);
		inicial.put("Vermut", 15);
		inicial.put("Cava", 18);

		// Sustituimos el contenido del repositorio y guardamos el fichero stock.data
		repositorio.getAll().clear();
		repositorio.getAll().putAll(inicial);
		if (repositorio.save()) {
			return "Stock inicializado correctamente.";
		}
		return "Error al guardar el stock.";
	}

	// ---------------------------------------------------------------
	// Paso previo: el usuario indica su nombre
	// ---------------------------------------------------------------

	@GetMapping("/")
	public String inicio(Model model) {
		model.addAttribute("cliente", new Cliente());
		model.addAttribute("carrito", new Carrito());
		return "nombre";
	}

	@PostMapping("/entrar")
	public String entrar(@Validated @ModelAttribute("cliente") Cliente cliente, BindingResult bindingResult,
			@ModelAttribute("carrito") Carrito carrito, Model model) {
		if (bindingResult.hasErrors()) return "nombre";
		return mostrarCarrito(model, carrito, new ArrayList<>(), true);
	}

	// ---------------------------------------------------------------
	// Carrito
	// ---------------------------------------------------------------

	@GetMapping("/carrito")
	public String carrito(Model model) {
		// Los atributos de sesión ya están disponibles en el modelo
		Cliente cliente = (Cliente) model.getAttribute("cliente");
		// Sin nombre no se puede comprar: se vuelve a la primera página
		if (cliente == null || cliente.getNombre() == null || cliente.getNombre().isBlank()) {
			return "redirect:/";
		}
		return mostrarCarrito(model, (Carrito) model.getAttribute("carrito"), new ArrayList<>(), true);
	}

	@PostMapping("/actualizar")
	public String actualizar(@Validated @ModelAttribute("carrito") Carrito carrito, BindingResult bindingResult,
			Model model) {
		return mostrarCarrito(model, carrito, new ArrayList<>(), true);
	}

	@PostMapping("/finalizar")
	public String finalizar(@Validated @ModelAttribute("carrito") Carrito carrito,
			BindingResult bindingResult, @ModelAttribute("cliente") Cliente cliente, Model model) {

		List<String> avisos = new ArrayList<>();
		if (bindingResult.hasErrors()) {
			return mostrarCarrito(model, carrito, avisos, false);
		}
		Map<String, Integer> stock = stockActual();
		// Productos que el usuario quiere comprar (solo los de cantidad mayor que 0)
		Map<String, Integer> comprados = new LinkedHashMap<>();
		double total = 0;
		for (Map.Entry<String, Double> producto : PRECIOS.entrySet()) {
			String nombre = producto.getKey();
			Integer pedido = carrito.getCantidades().get(nombre);
			if (pedido == null || pedido == 0) continue;

			if (pedido > stock.get(nombre)) {
				avisos.add("No hay stock suficiente de " + nombre + ": pides " + pedido
						+ " y quedan " + stock.get(nombre) + ".");
			}
			comprados.put(nombre, pedido);
			total += pedido * producto.getValue();
		}
		if (comprados.isEmpty()) {
			avisos.add("El carrito está vacío.");
		}
		// Si hay algún problema no se toca el stock y se vuelve al carrito tal como estaba
		if (!avisos.isEmpty()) {
			avisos.add(0, "La compra no se ha podido realizar.");
			return mostrarCarrito(model, carrito, avisos, false);
		}
		// Todo correcto
		for (Map.Entry<String, Integer> producto : comprados.entrySet()) {
			String nombre = producto.getKey();
			repositorio.modify(nombre, stock.get(nombre) - producto.getValue());
		}
		// Se anota la compra en el fichero de log
		registrarCompra(cliente.getNombre(), comprados);
		// Se vacía el carrito (todas las cantidades a 0)
		carrito.getCantidades().replaceAll((nombre, cantidad) -> 0);
		model.addAttribute("comprados", comprados);
		model.addAttribute("total", total);
		return "compra";
	}

	// ---------------------------------------------------------------
	// Página del reponedor (sin control de acceso)
	// ---------------------------------------------------------------

	// Prepara el modelo de la página del reponedor y devuelve la plantilla
	private String mostrarReponedor(Model model) {
		model.addAttribute("productos", PRECIOS.keySet());
		model.addAttribute("stockActual", stockActual());
		return "reponedor";
	}

	@GetMapping("/reponedor")
	public String reponedor(Model model) {
		// El formulario empieza con el stock actual de cada producto
		Reposicion reposicion = new Reposicion();
		reposicion.getStock().putAll(stockActual());
		model.addAttribute("reposicion", reposicion);
		return mostrarReponedor(model);
	}

	@PostMapping("/reponedor")
	public String reponer(@Validated @ModelAttribute("reposicion") Reposicion reposicion,
			BindingResult bindingResult, Model model) {
		// Si hay errores se vuelve a mostrar el formulario con los avisos
		if (bindingResult.hasErrors()) return mostrarReponedor(model);

		// Se guarda el nuevo stock de cada producto (el repositorio guarda en disco)
		for (String producto : PRECIOS.keySet()) {
			Integer nuevo = reposicion.getStock().get(producto);
			if (nuevo != null) {
				repositorio.modify(producto, nuevo);
			}
		}
		model.addAttribute("mensaje", "Stock actualizado correctamente.");
		return mostrarReponedor(model);
	}

}