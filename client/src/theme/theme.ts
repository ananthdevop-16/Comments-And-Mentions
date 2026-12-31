import { createTheme, type MantineColorsTuple } from "@mantine/core";

const brand: MantineColorsTuple = [
  "#eef2ff",
  "#dce4ff",
  "#b7c7fc",
  "#91a8f5",
  "#6b88e9",
  "#4d70dd",
  "#315dd5",
  "#274db8",
  "#203f99",
  "#18317a",
];

export const theme = createTheme({
  respectReducedMotion: true,
  focusRing: "auto",
  components: {
    Button: { defaultProps: { radius: 8 } },
    Avatar: {
      defaultProps: { radius: 8 },
      styles: {
        placeholder: {
          backgroundColor: "var(--app-primary-light)",
          color: "var(--app-primary)",
          fontWeight: 600,
        },
      },
    },
    Modal: { defaultProps: { radius: 12, trapFocus: true, returnFocus: true } },
  },
  primaryColor: "brand",
  primaryShade: 6,

  colors: {
    brand,
  },

  fontFamily: "Inter, sans-serif",

  headings: {
    fontFamily: "Inter, sans-serif",
    fontWeight: "600",
  },

  defaultRadius: "md",

  spacing: {
    xs: "8px",
    sm: "12px",
    md: "16px",
    lg: "24px",
    xl: "32px",
  },
});