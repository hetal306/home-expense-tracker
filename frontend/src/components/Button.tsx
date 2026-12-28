import type { ComponentProps } from 'react'

const SHAPES = {
  pill: 'px-5',
  round: 'w-11',
}

interface ButtonProps extends Omit<ComponentProps<'button'>, 'className' | 'type'> {
  shape?: keyof typeof SHAPES
}

export function Button({ shape = 'pill', ...props }: ButtonProps) {
  return (
    <button
      type="button"
      className={`h-11 shrink-0 cursor-pointer rounded-full border border-line bg-panel font-medium hover:border-ink disabled:cursor-default disabled:text-muted disabled:opacity-50 disabled:hover:border-line ${SHAPES[shape]}`}
      {...props}
    />
  )
}
