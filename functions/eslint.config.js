const js = require("@eslint/js");
const globals = require("globals");

module.exports = [
  js.configs.recommended,
  {
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: "commonjs",
      globals: {
        ...globals.node,
      },
    },
    rules: {
      "quotes": ["error", "double"],
      "max-len": ["error", { "code": 120 } ],
      "object-curly-spacing": ["error", "always"],
      "indent": ["error", 2],
    },
  },
]; 