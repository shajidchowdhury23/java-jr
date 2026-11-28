/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      screens: {
        // Two columns only on a computer: a wide window AND a mouse or trackpad as the main pointer.
        // A phone or tablet (touch) always stacks the terminal below the editor, even when held sideways.
        desktop: { raw: '(min-width: 1024px) and (hover: hover) and (pointer: fine)' },
      },
      fontFamily: {
        sans: ['Inter', 'ui-sans-serif', 'system-ui', 'sans-serif'],
        mono: ['"Fira Code"', 'ui-monospace', 'Consolas', 'monospace'],
      },
      colors: {
        paper: '#fbf9f6',
        java: {
          50: '#f2f9f6',
          100: '#d8f3dc',
          200: '#b7e4c7',
          500: '#2d6a4f',
          600: '#1b4332',
          700: '#081c15',
        },
      },
    },
  },
  plugins: [],
};