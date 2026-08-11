/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        // AWS Console inspired dark sidebar palette
        'aws-dark': '#232f3e',
        'aws-darker': '#1a242f',
        'aws-darkest': '#0f1b2a',
        'aws-blue': '#2074d5',
        'aws-orange': '#ff9900',
        'aws-hover': '#2d3d50',
        'aws-active': '#1a73e8',
        'aws-border': '#354150',
        'aws-text': '#d5dbdb',
        'aws-muted': '#879596',
      },
      fontFamily: {
        sans: ['Amazon Ember', 'Helvetica Neue', 'Arial', 'sans-serif'],
      },
    },
  },
  plugins: [],
};
