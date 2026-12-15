---
title: 'Contribución de docs'
description: 'Cómo ejecutar el sitio de documentación localmente, las convenciones de página, reglas de enlaces, screenshots y cómo se manejan las traducciones.'
sidebar:
  label: 'Contribución de docs'
  order: 3
---

La documentación vive en este repositorio bajo `docs-site/` (Astro + Starlight) y se despliega desde `main`. El contenido en inglés está en `docs-site/src/content/docs/` (la locale raíz) y el contenido en español en `docs-site/src/content/docs/es/`.

## Ejecutarlo localmente

```
cd docs-site
npm ci
npm run dev          # vista previa en vivo en http://localhost:4321/torn-efficient/
```

Antes de abrir una PR que toque el sitio, ejecuta el check (hace type-checking y una build completa):

```
npm run check        # astro check && astro build
node scripts/check-doc-paths.mjs   # cada path del repo citado debe existir; se aplican las reglas de enlaces
```

## Convenciones de página

- Cada página empieza con frontmatter: `title`, `description` y `sidebar` (`label` + entero `order`). El order de la sidebar determina la posición dentro de su sección en `astro.config.mjs`.
- Un `.md` plano está bien para páginas solo de texto. Usa `.mdx` cuando una página importa componentes o imágenes (p. ej. screenshots).
- **Enlaces**: enlaces relativos dentro del sitio, o absolutos que empiecen por el base path `/torn-efficient/` (el sitio se despliega bajo `https://mariob88.github.io/torn-efficient/`). No uses otros paths absolutos — se rompen en GitHub Pages.
- Termina las páginas con un bloque corto **Relacionado** de 2–3 enlaces cruzados, al estilo de las páginas existentes.
- Sin páginas stub: si una página aún no tiene contenido real, no publiques un marcador "próximamente" — déjala fuera de la sidebar hasta que exista.

## Citar paths de código

Cuando un doc cita un path del repo entre backticks (cualquier cosa bajo `app/`, `docs/` o `.github/`), ese path debe existir en el repositorio — `node scripts/check-doc-paths.mjs` lo verifica en cada PR de docs. Si renombras o mueves un archivo, actualiza sus citas en la misma PR.

## Contenido generado

- **Code map** (`reference/code-map.md`, EN y ES) se genera desde las fuentes Kotlin: ejecuta `npm run gen:code-map` tras cualquier cambio en `app/src/main/kotlin/` que añada, borre o renombre archivos, y versiona el resultado.
- **Screenshots**: las capturas crudas van en un directorio `raw/`; `bash scripts/optimize-screenshots.sh <raw-dir>` recorta la barra de estado, redimensiona a 900 px de ancho máximo, convierte a WebP (q82), elimina los metadatos y escribe en `src/assets/screenshots/`. Nunca versiones PNG crudos.

## Traducciones

- **El inglés es la fuente de verdad.** Escribe o actualiza primero la página EN; la edición en español (`docs-site/src/content/docs/es/`) se traduce de ella en una pasada separada (Fase 4 del plan de docs).
- No traduzcas a mano los archivos generados: `gen-code-map.mjs` escribe ambas versiones de idioma.
- Los términos de juego deben mantenerse consistentes con el [Glosario](/torn-efficient/es/reference/glossary/) — esa página hace doble función como checklist de traducción.
- **Aviso de traducción desactualizada.** Cuando actualices una página EN cuya contraparte ES no se actualice en la misma PR, marca la página ES como rezagada para que los lectores sepan que puede ir por detrás:

  ```mdx
  ---
  enUpdated: "2026-12-11"   # fecha del cambio EN más reciente — cítala entre comillas, YAML interpretaría una fecha suelta como un objeto
  ---

  <TranslationNotice enUpdated="2026-12-11" />
  ```

  (La página debe ser `.mdx` para que la etiqueta del componente funcione.) Elimina ambos una vez que la página ES se ponga al día.

---

**Relacionado**
- [Contribuir → Checklist de PR](/torn-efficient/es/contributing/pr-checklist/)
- [Referencia → Code map](/torn-efficient/es/reference/code-map/)
- [Referencia → Glosario](/torn-efficient/es/reference/glossary/)
