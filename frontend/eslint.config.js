import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import tseslint from 'typescript-eslint'
import { defineConfig, globalIgnores } from 'eslint/config'

const fsdImportRule = (disallowedGroups, message) => ({
  'no-restricted-imports': [
    'error',
    {
      patterns: disallowedGroups.map((group) => ({ group: [group], message })),
    },
  ],
})

export default defineConfig([
  globalIgnores(['dist', 'coverage']),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      ecmaVersion: 2020,
      globals: globals.browser,
    },
  },
  {
    files: ['src/shared/**/*.{ts,tsx}'],
    rules: fsdImportRule(
      ['**/app/**', '**/pages/**', '**/widgets/**', '**/features/**', '**/entities/**'],
      'shared 레이어는 최하위 레이어이며 상위 레이어를 import 할 수 없습니다.'
    ),
  },
  {
    files: ['src/entities/**/*.{ts,tsx}'],
    rules: fsdImportRule(
      ['**/app/**', '**/pages/**', '**/widgets/**', '**/features/**'],
      'entities 레이어는 app/pages/widgets/features 레이어를 import 할 수 없습니다.'
    ),
  },
  {
    files: ['src/features/**/*.{ts,tsx}'],
    rules: fsdImportRule(
      ['**/app/**', '**/pages/**', '**/widgets/**'],
      'features 레이어는 app/pages/widgets 레이어를 import 할 수 없습니다.'
    ),
  },
  {
    files: ['src/widgets/**/*.{ts,tsx}'],
    rules: fsdImportRule(
      ['**/app/**', '**/pages/**'],
      'widgets 레이어는 app/pages 레이어를 import 할 수 없습니다.'
    ),
  },
  {
    files: ['src/pages/**/*.{ts,tsx}'],
    rules: fsdImportRule(
      ['**/app/**'],
      'pages 레이어는 app 레이어를 import 할 수 없습니다.'
    ),
  },
])
