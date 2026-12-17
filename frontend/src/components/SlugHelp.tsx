import { CircleAlert } from 'lucide-react';
import { useId, useRef, useState } from 'react';
import { useLocale } from '../lib/i18n';

export function SlugHelp() {
  const { t } = useLocale();
  const tooltipId = useId();
  const trigger = useRef<HTMLButtonElement>(null);
  const [visible, setVisible] = useState(false);
  const [pinned, setPinned] = useState(false);
  const [position, setPosition] = useState({ left: 12, top: 12 });

  function show() {
    const rect = trigger.current?.getBoundingClientRect();
    if (rect) {
      const width = Math.min(288, window.innerWidth - 24);
      setPosition({
        left: Math.max(12, Math.min(rect.left + rect.width / 2 - width / 2, window.innerWidth - width - 12)),
        top: Math.min(rect.bottom + 8, window.innerHeight - 150),
      });
    }
    setVisible(true);
  }

  return (
    <span className={`slug-help${visible ? ' slug-help--open' : ''}`}>
      <button
        ref={trigger}
        type="button"
        className="slug-help__trigger"
        aria-label={t('slug.helpLabel')}
        aria-describedby={tooltipId}
        aria-expanded={visible}
        onMouseEnter={show}
        onMouseLeave={() => !pinned && setVisible(false)}
        onFocus={show}
        onBlur={() => !pinned && setVisible(false)}
        onClick={() => {
          const nextPinned = !pinned;
          setPinned(nextPinned);
          if (nextPinned) show();
          else setVisible(false);
        }}
      >
        <CircleAlert size={15} aria-hidden="true" />
      </button>
      <span id={tooltipId} role="tooltip" className="slug-help__tooltip" style={position}>
        {t('slug.helpText')}
      </span>
    </span>
  );
}

export function SlugDisplay({ value }: { value: string }) {
  return (
    <span className="slug-display">
      <code>{value}</code>
      <SlugHelp />
    </span>
  );
}
