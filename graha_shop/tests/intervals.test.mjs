import {isCalendarDate,exceedsConcurrentLimit} from '../lib/domain/intervals.ts';
import assert from 'node:assert/strict';
assert.equal(isCalendarDate('2026-02-30'),false);
assert.equal(isCalendarDate('2024-02-29'),true);
assert.equal(exceedsConcurrentLimit([[8,10],[9,11],[10,12]],8,12),false);
assert.equal(exceedsConcurrentLimit([[8,10],[8,10],[8,10]],9,11),true);
assert.equal(exceedsConcurrentLimit([[8,10],[8,10],[8,10]],10,11),false);
console.log('5 assertions passed');
