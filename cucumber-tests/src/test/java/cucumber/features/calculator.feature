#language:en
#encoding:utf-8

Feature: Test the calculator

  @smoke
  Scenario Outline: Add successfully
    Given I tap the <N1> button
    When I tap the add button
    And I enter the value <N2>
    Then the result should be <Result>

    Examples:
      | N1  | N2  | Result |
      | 1   | 1   | 2      |
      | 2   | 2   | 4      |
      | 3   | 3   | 6      |
      | 4   | 4   | 8      |
      | 5   | 5   | 10     |
      | 6   | 10  | 16     |
      | 7   | 7   | 14     |
      | 8   | 8   | 16     |
      | 9   | 90  | 99     |
      | 10  | 500 | 510    |

  @smoke
  Scenario Outline: Multiply successfully
    Given I tap the <N1> button
    When I tap the multiply button
    And I enter the value <N2>
    Then the result should be <Result>

    Examples:
      | N1  | N2 | Result |
      | 1   | 1  | 1      |
      | 2   | 2  | 4      |
      | 3   | 3  | 9      |
      | 4   | 4  | 16     |
      | 5   | 5  | 25     |
      | 6   | 7  | 42     |
      | 8   | 8  | 64     |
      | 9   | 9  | 81     |
      | 10  | 10 | 100    |
      | 12  | 12 | 144    |
