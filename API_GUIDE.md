# Shark Graph API — Guia de Uso
## Ejemplo: Weather Graph

Esta guia muestra como construir y ejecutar un workflow de temperatura
usando la API REST del framework, sin tocar codigo Java.

**Base URL:** `http://localhost:8080`

---

## Arquitectura del Weather Graph

```
[__START__]
     |
     v
[extraerLocalidad]   <- LLM (Ollama): extrae el lugar del texto libre
     |                  Input:  state["input"]
     |                  Output: state["locationName"]
     v
[obtenerCoordenadas] <- API Nominatim: localidad -> lat/lon
     |                  Input:  state["locationName"]
     |                  Output: state["lat"], state["lon"], state["displayName"]
     v
[obtenerTemperatura] <- API Open-Meteo: lat/lon -> temperatura actual
     |                  Input:  state["lat"], state["lon"]
     |                  Output: state["respuestaFinal"]
     v
[__END__]
```

---

## Paso 0 — Verificar tools disponibles

Antes de construir el grafo, consulta que beans (tools) estan registrados en el sistema.

```bash
curl --location 'http://localhost:8080/api/graphs/nodes/available' \
--header 'Content-Type: application/json'
```

**Respuesta esperada:**
```json
{
    "total": 3,
    "availableNodes": [
        "extraerLocalidad",
        "obtenerCoordenadas",
        "obtenerTemperatura"
    ]
}
```

---

## Paso 1 — Crear el grafo

Crea un grafo con el nombre `weatherGraph`. Este nombre sera el identificador unico
para todas las operaciones siguientes.

```bash
curl --location 'http://localhost:8080/api/graphs' \
--header 'Content-Type: application/json' \
--data '{
    "graphId": "weatherGraph"
}'
```

**Respuesta esperada:**
```json
{
    "message": "Grafo creado exitosamente",
    "graphId": "weatherGraph"
}
```

---

## Paso 2 — Agregar los nodos

Agrega cada nodo al grafo. El campo `nodeName` es el nombre logico dentro del grafo
y `beanName` es el nombre del bean de Spring que implementa la logica.

> **IMPORTANTE:** Todos los nodos deben ser agregados ANTES de crear los edges.
> Si agregas un edge que referencia un nodo no registrado, el grafo fallara al ejecutar.

### Nodo 1 — Extraer localidad (LLM)
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/nodes' \
--header 'Content-Type: application/json' \
--data '{
    "nodeName": "extraerLocalidad",
    "beanName": "extraerLocalidad"
}'
```

**Respuesta esperada:**
```json
{
    "message": "Nodo agregado exitosamente",
    "graphId": "weatherGraph",
    "nodeName": "extraerLocalidad",
    "beanName": "extraerLocalidad"
}
```

### Nodo 2 — Obtener coordenadas (Nominatim)
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/nodes' \
--header 'Content-Type: application/json' \
--data '{
    "nodeName": "obtenerCoordenadas",
    "beanName": "obtenerCoordenadas"
}'
```

### Nodo 3 — Obtener temperatura (Open-Meteo)
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/nodes' \
--header 'Content-Type: application/json' \
--data '{
    "nodeName": "obtenerTemperatura",
    "beanName": "obtenerTemperatura"
}'
```

---

## Paso 3 — Conectar los edges

Define el flujo de ejecucion conectando los nodos. Usa `__START__` como
origen del primer nodo y `__END__` como destino del ultimo.

### Edge 1: START -> extraerLocalidad
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/edges' \
--header 'Content-Type: application/json' \
--data '{
    "from": "__START__",
    "to": "extraerLocalidad"
}'
```

### Edge 2: extraerLocalidad -> obtenerCoordenadas
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/edges' \
--header 'Content-Type: application/json' \
--data '{
    "from": "extraerLocalidad",
    "to": "obtenerCoordenadas"
}'
```

### Edge 3: obtenerCoordenadas -> obtenerTemperatura
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/edges' \
--header 'Content-Type: application/json' \
--data '{
    "from": "obtenerCoordenadas",
    "to": "obtenerTemperatura"
}'
```

### Edge 4: obtenerTemperatura -> END
```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/edges' \
--header 'Content-Type: application/json' \
--data '{
    "from": "obtenerTemperatura",
    "to": "__END__"
}'
```

**Respuesta esperada (cada edge):**
```json
{
    "message": "Edge agregado exitosamente",
    "graphId": "weatherGraph",
    "from": "extraerLocalidad",
    "to": "obtenerCoordenadas"
}
```

---

## Paso 4 — Verificar el grafo armado

Antes de ejecutar, podes consultar como quedo el grafo.

```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph'
```

**Respuesta esperada:**
```json
{
    "graphId": "weatherGraph",
    "entryPoint": "extraerLocalidad",
    "nodes": [
        "extraerLocalidad",
        "obtenerCoordenadas",
        "obtenerTemperatura"
    ],
    "edges": {
        "__START__":          "extraerLocalidad",
        "extraerLocalidad":   "obtenerCoordenadas",
        "obtenerCoordenadas": "obtenerTemperatura",
        "obtenerTemperatura": "__END__"
    }
}
```

---

## Paso 5 — Ejecutar el grafo

Ejecuta el workflow pasando el texto libre del usuario en el campo `input`.

```bash
curl --location 'http://localhost:8080/api/graphs/weatherGraph/run' \
--header 'Content-Type: application/json' \
--data '{
    "input": "dame la temperatura de jujuy"
}'
```

**Respuesta esperada:**
```json
{
    "graphId": "weatherGraph",
    "respuesta": "Temperatura en Jujuy, Argentina: 12.5°C | Viento: 8.2 km/h | Condicion: Parcialmente nublado | Hora: 2026-05-21T22:00",
    "error": null,
    "state": {
        "input": "dame la temperatura de jujuy",
        "locationName": "Jujuy, Argentina",
        "lat": -23.1546219,
        "lon": -66.1110913,
        "displayName": "Jujuy, Argentina",
        "temperatura": 12.5,
        "viento": 8.2,
        "weatherCode": 2,
        "respuestaFinal": "Temperatura en Jujuy, Argentina: 12.5°C | ...",
        "_currentNode": "obtenerTemperatura"
    }
}
```

### Otros ejemplos de input

```bash
# Ciudad argentina
--data '{ "input": "como esta el clima en buenos aires" }'

# Ciudad con nombre compuesto
--data '{ "input": "temperatura en san carlos de bariloche" }'

# Ciudad internacional
--data '{ "input": "hace frio en madrid?" }'
```

---

## Otros endpoints utiles

### Listar todos los grafos creados
```bash
curl --location 'http://localhost:8080/api/graphs'
```

**Respuesta:**
```json
{
    "total": 1,
    "graphs": ["weatherGraph"]
}
```

### Eliminar un grafo
```bash
curl --location --request DELETE 'http://localhost:8080/api/graphs/weatherGraph'
```

**Respuesta:**
```json
{
    "message": "Grafo eliminado",
    "graphId": "weatherGraph"
}
```

---

## Resumen de endpoints

| Metodo   | URL                                    | Descripcion                        |
|----------|----------------------------------------|------------------------------------|
| `GET`    | `/api/graphs`                          | Listar todos los grafos            |
| `POST`   | `/api/graphs`                          | Crear un nuevo grafo               |
| `GET`    | `/api/graphs/{graphId}`                | Ver info de un grafo               |
| `DELETE` | `/api/graphs/{graphId}`                | Eliminar un grafo                  |
| `GET`    | `/api/graphs/nodes/available`          | Ver tools (beans) disponibles      |
| `POST`   | `/api/graphs/{graphId}/nodes`          | Agregar un nodo al grafo           |
| `POST`   | `/api/graphs/{graphId}/edges`          | Conectar dos nodos                 |
| `POST`   | `/api/graphs/{graphId}/run`            | Ejecutar el workflow               |

---

## Notas importantes

| Concepto | Detalle |
|---|---|
| `__START__` | Constante reservada para el nodo de entrada del grafo |
| `__END__`   | Constante reservada para indicar el fin del workflow |
| `beanName`  | Debe coincidir exactamente con el `@Component("nombre")` de la clase Java |
| `nodeName`  | Nombre logico dentro del grafo, puede ser diferente al `beanName` |
| Estado      | Cada ejecucion crea un estado nuevo e independiente |
| Persistencia | Los grafos viven en memoria, se pierden al reiniciar el servidor |
