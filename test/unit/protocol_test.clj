(ns unit.protocol-test)
(require (quote ui_test.protocol))
(println "valid:" (ui_test.protocol/valid-capabilities? {:verbs #{:click} :selectors #{:text}}))
(println "invalid:" (ui_test.protocol/valid-capabilities? {:verbs #{:clik} :selectors #{:text}}))
