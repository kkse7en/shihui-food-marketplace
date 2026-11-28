import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="50" d="M12 3l7 2.5v6c0 4.2-2.8 7.6-7 9.5c-4.2-1.9-7-5.3-7-9.5v-6L12 3Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.6s" values="50;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.7s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="10" stroke-dashoffset="10" d="M9 12l2 2l4-4">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.8s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
