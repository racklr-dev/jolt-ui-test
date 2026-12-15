# Selector matrix

| selector | cui | tui | gui | bui | meaning |
|---|---|---|---|---|---|
| :role | - | - | x | x | ARIA role |
| :name | - | - | x | x | accessible name |
| :text | x | x | x | - | visible text match |
| :css | - | - | x | x | CSS selector |
| :xpath | - | - | x | - | XPath |
| :test-id | - | - | x | x | data-test-id attribute |
| :object-name | - | - | x | - | AT-SPI object name |
| :region | x | x | x | - | named screen region |
| :cell | - | x | - | - | table cell |
| :line | x | x | - | - | screen line number |
| :path | - | - | x | - | state path |
| :index | x | x | x | x | positional index |
| :contains | x | x | x | x | substring match |

A step's `:target` keys must all be supported by the case's surface;
plan-time validation reports the unsupported ones by name.
