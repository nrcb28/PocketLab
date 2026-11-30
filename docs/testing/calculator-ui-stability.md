# Calculator interface and regression fixes

The expression editor uses TextFieldValue so keypad tokens replace the selected range or insert at the caret rather than always appending. AC clears only the expression; Ans reinserts the full binary64 complex result of the last successful evaluation, not its rounded display. Eight history entries of up to 2000 characters are retained in saved UI state. This is not durable storage. Result text supports selection and copy; variables and additional tools are collapsible. The laboratory has a searchable lazy list of its existing tools, and selecting the current tool preserves the draft. The angle toggle controls argument display only.

The complex tan/tanh large-argument paths avoid multiplying the finite angle by two (which could overflow before trigonometric evaluation). Tests exercise maximum finite binary64 angles. No physical UI, accessibility or performance test has yet been performed.
