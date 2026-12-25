# Asociación de enlaces en `resolver`

Origen: [Morphe Manager](https://github.com/MorpheApp/morphe-manager) en
`ad23db98208b8bd650a051ed70295890b5d660eb`, GPLv3 con los términos adicionales 7c y 7e de su `NOTICE`
(no falsear el origen ni usar su marca). `resolver` no es un producto de Morphe ni está avalado por ese proyecto.

Se adapta en `AppLinks.kt`:

- `AppLinksManager.getStatus`: dominios declarados y cuáles abre el navegador.
- `openAppOpenByDefaultSettings`: pantalla «Abrir de forma predeterminada», con los argumentos que evitan el cierre
  de Ajustes en One UI 4.

Divergencias intencionales: solo consulta los enlaces de la propia app y el cambio lo hace el usuario en Ajustes. No se
porta la selección mediante Shizuku o root: aquí se hace una sola vez y no compensa el permiso ni la dependencia.
