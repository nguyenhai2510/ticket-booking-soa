import * as React from 'react'
import { cn } from '@/lib/utils'

// Native selects retain their platform keyboard and assistive-technology behavior.
export const NativeSelect = React.forwardRef<HTMLSelectElement, React.ComponentProps<'select'>>(
  ({ className, ...props }, ref) => <select ref={ref} className={cn('rounded-md border border-input bg-background px-3 py-2 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50', className)} {...props} />
)
NativeSelect.displayName = 'NativeSelect'
