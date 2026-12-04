const {test}=require('node:test');
const assert=require('node:assert/strict');
test('sólo bot verificado o mantenedor pueden aportar un marcador Sonar único',async()=>{
    const {claveDeTicketConfiable:f}=await import('./sonar-ticket.js');
    const body='<!-- sonarcloud-issue-key: AX_123-abc -->';
    const t={user:{login:'externo',type:'User'},body};
    assert.equal(f(t),null);assert.equal(f(t,true),'AX_123-abc');
    assert.equal(f({...t,user:{login:'github-actions[bot]',type:'Bot'}}),'AX_123-abc');
    assert.equal(f({...t,user:{login:'github-actions[bot]',type:'User'}}),null);
    assert.equal(f({...t,body:body+'\n'+body},true),null);
    assert.equal(f({...t,body:'<!-- sonarcloud-issue-key: evil --> extra'},true),null);
});
