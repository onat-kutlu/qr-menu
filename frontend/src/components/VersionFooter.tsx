export function VersionFooter({ light = false }: { light?: boolean }) {
  return (
    <footer
      className={`version-footer ${light ? 'version-footer--light' : ''}`}
      aria-label={`QR Menu frontend version ${__APP_VERSION__}`}
    >
      QR Menu <span aria-hidden="true">·</span> v{__APP_VERSION__}
    </footer>
  );
}
