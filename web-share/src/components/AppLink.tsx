import type { AnchorHTMLAttributes, MouseEvent, ReactNode } from 'react';
import { isAppRouteHref } from '../hooks/useRoute';

interface AppLinkProps extends AnchorHTMLAttributes<HTMLAnchorElement> {
  href: string;
  onNavigate?: (href: string) => void;
  children: ReactNode;
}

export function AppLink({ href, onNavigate, onClick, children, ...rest }: AppLinkProps) {
  const handleClick = (e: MouseEvent<HTMLAnchorElement>) => {
    onClick?.(e);
    if (
      e.defaultPrevented ||
      e.button !== 0 ||
      e.metaKey ||
      e.ctrlKey ||
      e.shiftKey ||
      e.altKey ||
      rest.target === '_blank'
    ) {
      return;
    }

    if (onNavigate && (href.startsWith('#') || isAppRouteHref(href))) {
      e.preventDefault();
      if (href.startsWith('#')) {
        onNavigate(`/${href}`);
      } else {
        onNavigate(href);
      }
    }
  };

  return (
    <a href={href} onClick={handleClick} {...rest}>
      {children}
    </a>
  );
}
