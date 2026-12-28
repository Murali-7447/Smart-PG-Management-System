import { Loader2 } from 'lucide-react';

interface LoadingSpinnerProps {
  label?: string;
  fullScreen?: boolean;
}

export function LoadingSpinner({
  label = 'Loading...',
  fullScreen = false,
}: LoadingSpinnerProps) {
  const wrapperClass = fullScreen
    ? 'flex min-h-screen flex-col items-center justify-center gap-3 bg-slate-50'
    : 'flex flex-col items-center justify-center gap-2 py-12';

  return (
    <div className={wrapperClass}>
      <Loader2 className="h-7 w-7 animate-spin text-indigo-600" />
      <p className="text-sm font-medium text-slate-500">{label}</p>
    </div>
  );
}
